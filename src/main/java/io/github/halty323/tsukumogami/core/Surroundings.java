package io.github.halty323.tsukumogami.core;

import java.util.Set;

/** What stands around a transfer shrine. */
public record Surroundings(Set<Wishes.Warmth> warmth, Set<Wishes.Company> company, Set<Wishes.Metal> metals) {
    public Surroundings {
        warmth = Set.copyOf(warmth);
        company = Set.copyOf(company);
        metals = Set.copyOf(metals);
    }

    public boolean fulfil(Wishes.Wish wish) {
        return switch (wish) {
            case Wishes.Warmth w -> warmth.contains(w);
            case Wishes.Company c -> company.contains(c);
            case Wishes.Metal m -> metals.contains(m);
        };
    }
}
