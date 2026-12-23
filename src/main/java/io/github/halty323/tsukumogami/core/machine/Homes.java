package io.github.halty323.tsukumogami.core.machine;

import io.github.halty323.tsukumogami.core.machine.Sorting.Tenant;
import io.github.halty323.tsukumogami.core.machine.Stock.Chest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/** Which kind of item lives in which chests. What was the iron chest yesterday is the iron chest tomorrow. */
public final class Homes {
    /** The chests of each item. The first one is filled first. */
    private final Map<String, List<Integer>> homes = new TreeMap<>();

    public Homes() {}

    public Homes(Map<String, List<Integer>> homes) {
        homes.forEach((item, chests) -> this.homes.put(item, new ArrayList<>(chests)));
    }

    public Map<String, List<Integer>> all() {
        var all = new TreeMap<String, List<Integer>>();
        homes.forEach((item, chests) -> all.put(item, List.copyOf(chests)));
        return all;
    }

    public List<Integer> of(String item) {
        return List.copyOf(homes.getOrDefault(item, List.of()));
    }

    public void forget() {
        homes.clear();
    }

    /** Finds enough room for everybody, and changes as little as possible. */
    void settle(List<Tenant> tenants, List<Chest> chests, int[] sizes) {
        new Settling(tenants, chests, sizes).settle();
    }

    private final class Settling {
        private final List<Tenant> tenants;
        private final List<Chest> chests;
        /** How many slots there are for things that may be sorted. */
        private final int[] sizes;
        private final int[] spare;
        /** How many kinds live in each chest, and how many of them need room there. */
        private final int[] residents;
        private final int[] present;
        /** Homes of things that aren't here right now. */
        private final Map<Chest, Set<String>> waiting = new HashMap<>();

        Settling(List<Tenant> tenants, List<Chest> chests, int[] sizes) {
            this.tenants = tenants;
            this.chests = chests;
            this.sizes = sizes;
            spare = new int[sizes.length];
            residents = new int[sizes.length];
            present = new int[sizes.length];
        }

        void settle() {
            moveIn();
            share();
            for (int i = 0; i < chests.size() && spreadOut(); i++) share();
            write();
        }

        /** Everybody goes back to where they lived. */
        private void moveIn() {
            var byId = new HashMap<Integer, Chest>();
            for (var chest : chests) byId.put(chest.id(), chest);
            var known = new HashMap<String, List<Tenant>>();
            for (var tenant : tenants) known.computeIfAbsent(tenant.id, id -> new ArrayList<>()).add(tenant);
            homes.forEach((item, ids) -> {
                for (int id : ids) {
                    var chest = byId.get(id);
                    if (chest == null) continue;
                    var tenant = known.getOrDefault(item, List.of()).stream().filter(one -> one.mayLiveIn(chest)).findFirst();
                    if (tenant.isPresent()) addHome(tenant.get(), chest);
                    else if (!known.containsKey(item)) waiting.computeIfAbsent(chest, one -> new HashSet<>()).add(item);
                }
            });
        }

        private void addHome(Tenant tenant, Chest chest) {
            tenant.homes.add(chest);
            residents[chest.index]++;
        }

        /** Counts who needs how much, and finds more chests for those who don't have enough. */
        private void share() {
            System.arraycopy(sizes, 0, spare, 0, sizes.length);
            Arrays.fill(present, 0);
            for (var tenant : tenants) {
                tenant.quota.clear();
                tenant.homeless = tenant.need;
                for (var home : tenant.homes) reserve(tenant, home);
            }
            var seekers = new ArrayList<>(tenants.stream().filter(tenant -> tenant.homeless > 0).toList());
            if (seekers.isEmpty()) return;
            seekers.sort(Comparator.comparingInt((Tenant tenant) -> -tenant.mostInOneChest()).thenComparing(tenant -> tenant.id));
            long unused = chests.stream().filter(chest -> isFree(chest) || isUnused(chest)).count();
            if (seekers.size() > unused) seekers.sort(oneOfEachGroupFirst(seekers));
            // Everybody gets one chest before anybody gets a second one.
            for (boolean found = true; found;) {
                found = false;
                for (var tenant : seekers) {
                    if (tenant.homeless == 0) continue;
                    var home = find(tenant);
                    if (home == null) continue;
                    addHome(tenant, home);
                    reserve(tenant, home);
                    found = true;
                }
            }
        }

        private Comparator<Tenant> oneOfEachGroupFirst(List<Tenant> seekers) {
            var groups = new HashSet<String>();
            for (var tenant : tenants) {
                if (!tenant.quota.isEmpty()) groups.add(tenant.group);
            }
            var first = new LinkedHashSet<Tenant>();
            var bySize = Comparator.comparingInt((Tenant tenant) -> -tenant.need).thenComparing(tenant -> tenant.id);
            for (var tenant : seekers.stream().sorted(bySize).toList()) {
                if (groups.add(tenant.group)) first.add(tenant);
            }
            return Comparator.comparing((Tenant tenant) -> !first.contains(tenant)).thenComparing(bySize);
        }

        private void reserve(Tenant tenant, Chest home) {
            // Whoever lives far away waits until somebody goes there.
            int slots = home.view.isFarAway() ? tenant.homeless : Math.min(tenant.homeless, spare[home.index]);
            tenant.homeless -= slots;
            if (home.view.isFarAway() || slots <= 0) return;
            spare[home.index] -= slots;
            tenant.quota.put(home, slots);
            present[home.index]++;
        }

        private boolean isOpen(Chest chest) {
            return !chest.view.blocked() && !chest.view.isFarAway() && sizes[chest.index] > 0;
        }

        private boolean isFree(Chest chest) {
            return residents[chest.index] == 0 && isOpen(chest) && !waiting.containsKey(chest);
        }

        /** Whether somebody could live here, but needs no room. */
        private boolean isUnused(Chest chest) {
            return present[chest.index] == 0 && isOpen(chest);
        }

        private @Nullable Chest find(Tenant tenant) {
            var free = best(tenant, this::isFree);
            if (free != null) return free;
            var unused = best(tenant, this::isUnused);
            if (unused != null) {
                waiting.remove(unused);
                for (var other : tenants) other.homes.remove(unused);
                residents[unused.index] = 0;
                return unused;
            }
            Chest best = null;
            int alike = 0;
            for (var chest : tenant.allowed()) {
                if (!isOpen(chest) || spare[chest.index] <= 0 || tenant.homes.contains(chest)) continue;
                int group = tenants.stream().filter(other -> other.group.equals(tenant.group))
                        .mapToInt(other -> other.quota.getOrDefault(chest, 0)).sum();
                if (best == null || group > alike || group == alike && spare[chest.index] > spare[best.index]) {
                    best = chest;
                    alike = group;
                }
            }
            return best;
        }

        /** The chest that already holds the most of it. */
        private @Nullable Chest best(Tenant tenant, Predicate<Chest> fitting) {
            Chest best = null;
            int most = 0;
            for (var chest : tenant.allowed()) {
                if (tenant.homes.contains(chest) || !fitting.test(chest)) continue;
                int here = tenant.countIn(chest);
                if (best == null || here > most) {
                    best = chest;
                    most = here;
                }
            }
            return best;
        }

        /**
         * When there is a new chest, the largest thing that shares one moves out into it.
         *
         * @return whether somebody has moved
         */
        private boolean spreadOut() {
            if (chests.stream().noneMatch(this::isFree)) return false;
            Tenant largest = null;
            Chest old = null;
            for (var tenant : tenants) {
                for (var home : tenant.homes) {
                    var slots = tenant.quota.get(home);
                    if (slots == null || present[home.index] < 2) continue;
                    if (largest != null && slots <= largest.quota.get(old) || best(tenant, this::isFree) == null) continue;
                    largest = tenant;
                    old = home;
                }
            }
            if (largest == null) return false;
            var home = best(largest, this::isFree);
            largest.homes.set(largest.homes.indexOf(old), home);
            residents[old.index]--;
            residents[home.index]++;
            return true;
        }

        private void write() {
            homes.clear();
            waiting.forEach((chest, items) -> items.forEach(item -> homes.computeIfAbsent(item, id -> new ArrayList<>()).add(chest.id())));
            for (var tenant : tenants) {
                if (tenant.homes.isEmpty()) continue;
                homes.computeIfAbsent(tenant.id, id -> new ArrayList<>()).addAll(tenant.homes.stream().map(Chest::id).toList());
            }
        }
    }
}
