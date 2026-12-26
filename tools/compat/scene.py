"""Writes the scene that every setup is compared on: scene.py [part...] > pictures.scene

Without parts it's all fifteen parts with pictures. "speed" compares our gear with Minecraft's iron gear, and "world" builds
a world to walk through on a real computer. It lands in saves/compat of the run."""
import json, pathlib, sys
steps = {'start': []}
part = 'start'
def begin(name):
    global part, seed
    part, seed = name, 1000 * len(steps); steps[name] = []
def do(*lines): steps[part].extend(lines)
def server(*lines): do(*('server ' + l for l in lines))
def shot(name, wait=12): do(f'wait {wait}', f'shot {name}')
def stand_at(x, y, z, yaw, pitch=0): server(f'tp Tester {x} {y} {z} {yaw} {pitch}')

GEAR = {'pickaxe': 'iron,wood,string', 'axe': 'copper,bamboo,leather', 'shovel': 'gold,bone,vine', 'sword': 'diamond,wood,string',
        'helmet': 'iron,wool,string', 'chestplate': 'copper,leather,vine', 'leggings': 'gold,bamboo,leather', 'boots': 'diamond,wool,string'}
RELICS = ['lantern', 'broom', 'umbrella', 'mirror', 'lute', 'sandals']
METALS = ['copper', 'iron', 'gold', 'diamond']
MOODS = [-90, -40, 0, 40, 90]
seed = 0
def item(body, mood=0, how='', parts=None, spirit=None):
    """Lantern and broom spirits take turns, and each item has its own random look."""
    global seed
    seed += 1
    spirit = spirit or ('lantern', 'broom')[seed % 2]
    if body in RELICS: words = [body, body]
    elif body == 'potato': words = [body, 'lantern']
    else: words = [body, parts or GEAR[body], spirit]
    return ' '.join([str(seed), *words, str(mood), how]).strip()

# A platform in the sky, with nothing moving.
server('gamerule spawn_mobs false', 'gamerule advance_time false', 'gamerule advance_weather false', 'gamerule send_command_feedback false', 'recipe give Tester *',
       'forceload add 0 0 63 63', 'time set noon', 'weather clear', 'fill 0 99 0 60 99 60 smooth_stone')
stand_at(8, 100, 5, 180)
server('tick freeze')
do('gametime 1000', 'wait 60')

# 1. Every kind of gear in every mood, and every expression
begin('1')
server('setblock 2 100 2 chest[facing=south,type=right]', 'setblock 3 100 2 chest[facing=south,type=left]')
do('wait 2')
row = ['lantern', 'broom', 'pickaxe', 'axe', 'shovel', 'sword', 'helmet', 'chestplate', 'leggings']
slots = [(body, mood, '') for mood in MOODS for body in row] + [('boots', m, '') for m in MOODS] + [('potato', m, '') for m in MOODS[:4]]
for i, (body, mood, how) in enumerate(slots):
    do(f"item block/{'2' if i < 27 else '3'},100,2/{i % 27} {item(body, mood, how)}")
for r, how in enumerate(['uncanny', 'scared', 'asleep']):
    for c, body in enumerate(row): do(f'item player/{9 + r * 9 + c} {item(body, 0, how)}')
for c, body in enumerate(GEAR): do(f"item player/{c} 7 {body} {GEAR[body]} none")
do('open 2,100,2', 'wait 10', 'mouse 5 700'); shot('01-every-item', 20); do('close')
server('clear Tester')

# 2. Item frames and dropped items
begin('2')
server('fill 4 100 9 16 104 9 stone_bricks')
bodies = [*GEAR, 'lantern', 'broom', 'potato']
for i, body in enumerate(bodies + ['lantern']):
    x, y = 5 + i % 6 * 2, 103 - i // 6 * 2
    server(f'summon item_frame {x} {y} 10 {{Facing:3b,Fixed:1b,block_pos:[I;{x},{y},10],Tags:["frame{i}"]}}')
    do(f"item tag/frame{i}/mainhand {item(body, 90, 'uncanny' if i == 11 else '')}")
for i, body in enumerate(bodies): do(f'item drop/{5 + i},100,12 {item(body, 40)}')
stand_at(10.5, 100, 16, 180, 0)
do('hud'); shot('02-frames-and-drops', 30); do('hud')

# 3. Held items
begin('3')
for name, main, off in [('tools', ('pickaxe', 90, ''), ('lantern', 0, '')), ('sword-broom', ('sword', -90, ''), ('broom', 40, '')),
                        ('uncanny', ('axe', 0, 'uncanny'), ('lantern', 0, 'uncanny'))]:
    stand_at(8, 100, 20, 0)
    do(f'item player/0 {item(*main, spirit="broom")}', f'item worn/offhand {item(*off)}')
    shot('03-first-person-' + name, 45)
    do('camera front'); shot('03-third-person-' + name); do('camera first')
server('clear Tester')

# 4. Worn suits
begin('4')
suits = [(METALS[i], ('leather', 'wool', 'bamboo', 'wool')[i], ('string', 'leather', 'vine', 'string')[i]) for i in range(4)]
PIECES = {'helmet': 'head', 'chestplate': 'chest', 'leggings': 'legs', 'boots': 'feet'}
def settle():
    """Clothes and new things only reach the player when time runs."""
    server('tick step 3'); do('wait 6', 'gametime 1000')
def dress(where, parts, mood, how=''):
    for piece, slot in PIECES.items(): do(f'item {where}/{slot} {item(piece, mood, how, ",".join(parts))}')
for i, parts in enumerate(suits):
    server(f'summon armor_stand {5 + i * 2} 100 28 {{NoBasePlate:1b,ShowArms:1b,Tags:["suit{i}"]}}')
    dress(f'tag/suit{i}', parts, MOODS[i + 1], 'uncanny' if i == 3 else '')
stand_at(8, 100, 32.5, 180, 5); settle()
do('hud'); shot('04-suits-day', 25)
server('time set midnight'); shot('04-suits-night', 25); server('time set noon')
dress('worn', suits[2], 90)
stand_at(8, 100, 40, 0); do('camera front'); shot('04-suit-on-player', 25); do('camera first')
do('hud')
server('clear Tester', 'fill 20 100 24 28 105 34 glass', 'fill 21 100 25 27 104 33 water',
       'summon armor_stand 23 100 27 {NoBasePlate:1b,NoGravity:1b,Tags:["wet"]}', 'summon armor_stand 25 100 27 {NoBasePlate:1b,NoGravity:1b,Tags:["wet2"]}')
dress('tag/wet', suits[1], 40); dress('tag/wet2', suits[3], 90); settle()
stand_at(24.5, 100, 31, 180); shot('04-suits-under-water', 30)

# 5. Ores through stone, and hidden monsters
begin('5')
server('fill 40 100 4 52 106 10 stone')
for x, y, z, ore in [(43, 101, 9, 'coal'), (45, 102, 8, 'iron'), (46, 103, 9, 'gold'), (47, 101, 7, 'diamond'), (48, 102, 9, 'redstone'),
                     (49, 101, 8, 'emerald'), (44, 103, 7, 'lapis'), (46, 101, 10, 'copper')]: server(f'setblock {x} {y} {z} {ore}_ore')
do(f"item player/0 {item('pickaxe', 90, spirit='lantern')}")
# Ores only light up while time runs, and only for three of every ten seconds.
stand_at(46.5, 100, 14, 180, 0); do('wait 40'); server('tick unfreeze', 'tick rate 5'); do('wait 5', 'gametime 1000')
shot('05-ore-glow-with-hand', 8); do('hud', 'gametime 1000'); shot('05-ore-glow', 8); do('hud'); server('clear Tester'); do('wait 5'); server('tick rate 20', 'tick freeze'); do('gametime 1000')
server('fill 40 100 24 56 106 40 stone', 'fill 41 101 33 55 105 39 air', 'fill 41 101 25 55 105 31 air', 'setblock 48 105 38 glowstone')
for i, mob in enumerate(['zombie', 'skeleton', 'creeper', 'spider', 'cow']):
    server(f'summon {mob} {43 + i * 2.5} 101 28 {{NoAI:1b,Silent:1b,PersistenceRequired:1b}}')
do(f"item worn/head {item('helmet', 90, spirit='lantern')}")
stand_at(48.5, 101, 37, 180, 0); do('hud'); shot('05-hidden-monsters', 40); do('hud')
server('clear Tester', 'summon zombie 10 100 48 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:["hit"]}')
do(f"item player/0 {item('sword', 90, spirit='lantern')}")
stand_at(10.5, 100, 50.5, 180, 20); do('wait 30', 'attack'); shot('05-monster-after-a-hit', 15)
server('clear Tester', 'kill @e[tag=hit]')

# 6. Bench and shrines
begin('6')
server('setblock 30 100 4 tsukumogami:craftsmans_bench')
stand_at(30.5, 100, 6.5, 180, 30); shot('06-bench-block', 20)
do('open 30,100,4', 'wait 10', f"menu 0 {item('pickaxe', 40, spirit='lantern')}", 'menu 1 minecraft:gold_ingot 3', 'mouse 5 700')
shot('06-bench-screen', 10); do('close'); server('clear Tester')
server('setblock 32 100 14 tsukumogami:transfer_shrine', 'setblock 30 100 14 tsukumogami:small_shrine', 'setblock 34 100 14 tsukumogami:small_shrine',
       'setblock 31 100 12 campfire', 'setblock 33 100 12 oak_leaves[persistent=true]', 'setblock 32 100 12 copper_block')
do('wait 2', f"item block/30,100,14/0 123 lantern lantern 40", 'item block/34,100,14/0 9 sword gold,wood,string none')
stand_at(32.5, 100, 17, 180, 30); shot('06-shrines', 30)
stand_at(32.5, 100, 16.5, 180, 45)
server('tick rate 5', 'tick unfreeze'); do('wait 5', 'use')
shot('06-transfer-running', 25); shot('06-transfer-running-2', 25)
server('tick rate 20'); shot('06-transfer-done', 160); server('tick freeze'); do('gametime 1000')

# 7. The stare, with time running slowly. It starts 40 ticks after the trigger and lasts 200
begin('7')
stand_at(12, 100, 55, 0)
for i, body in enumerate(row): do(f'item player/{i} {item(body, 40)}')
server('gamemode survival Tester', 'tick rate 5', 'tick unfreeze')
do('wait 5', 'player tsukumogami trigger stare', 'wait 45', 'inventory', 'wait 2', 'mouse 5 700'); shot('07-stare', 2)
do('close'); server('tick rate 20', 'tick freeze', 'gamemode creative Tester', 'clear Tester')

# 8. A dream, a fortune, the notebook, the building guide, the sockets and the zoom. Dream and fortune run on the clock
begin('8')
PICKAXE = '5 pickaxe iron,wood,string lantern 40'
def press_n(name): do('press n'); shot(name); do('press Escape')
server('setblock 48 100 50 tsukumogami:upgrading_core[facing=south]', 'setblock 40 100 50 tsukumogami:small_shrine',
       'fill 46 100 52 47 101 52 stone', 'item replace entity Tester hotbar.1 with tsukumogami:notebook')
stand_at(48.5, 100, 52.6, 180, 25)
do(f'item player/0 {PICKAXE}'); do('wait 45'); server('tick rate 5', 'tick unfreeze')
do('wait 5', 'player tsukumogami dream'); shot('08-dream', 70); shot('08-flying-light', 65)
server('tick rate 20'); do('wait 40'); press_n('08-notebook-machine')
do('wait 5', 'use', 'wait 5'); stand_at(48.5, 101, 55.5, 180, 15); shot('08-building-guide', 25)
do(f'item player/0 {PICKAXE}', 'wait 5', 'player tsukumogami grow 15'); stand_at(40.5, 100, 52.6, 180, 25); do('wait 30', 'use', 'wait 10')
server('item replace entity Tester hotbar.0 with paper'); do('wait 5'); server('tick rate 5')
do('wait 5', 'use'); shot('08-fortune', 30)
server('tick rate 20'); do('wait 160'); press_n('08-notebook-ritual')
do(f'item player/0 {item("pickaxe", 90)} legendary +spring_hammer,spring_hammer,spirit_lens,oil_can')
server('gamemode survival Tester'); do('wait 5', 'inventory', 'wait 5', 'mouse 496 494'); shot('08-sockets', 10); do('close')
server('summon husk 42.5 100 43 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:9f,Tags:["seen"]}', 'clear Tester')
do(f'item worn/head {item("helmet", 90)} epic +clockwork_eye,clockwork_eye,clockwork_eye')
stand_at(42.5, 100, 56, 180, 0); do('wait 20', 'hold v'); shot('08-zoom', 25); do('release v')
server('tick freeze', 'kill @e[tag=seen]', 'gamemode creative Tester', 'clear Tester'); do('gametime 1000')

# 9. The relics, the tooltips, what a hammer breaks, and the calls that draw something of their own
begin('9')
stand_at(76.5, 101, 18.5, 180); do('wait 40')
server('fill 62 99 0 90 99 40 smooth_stone', 'tp Tester 76.5 100 18.5 180 0')
for i, body in enumerate(RELICS[2:] * 2): do(f'item player/{i} {item(body, 90 if i < 4 else -90)}')
do(f'item player/8 {item("sword", 90, spirit="umbrella")} legendary +lightning_coil,extending_arm,oil_can,flywheel,spirit_lens', 'wait 5')
server('gamemode survival Tester'); do('wait 5', 'inventory', 'wait 5', 'mouse 550 494')
shot('09-relic-tooltip', 10); do('mouse 784 494'); shot('09-gear-tooltip', 10); do('hold Shift_L'); shot('09-gear-tooltip-shift', 10); do('release Shift_L', 'close')
server('clear Tester', 'fill 72 100 14 81 106 16 stone', 'setblock 76 102 16 diamond_ore')
do(f'item player/0 {item("pickaxe", 90, spirit="umbrella")} legendary +spring_hammer')
stand_at(76.5, 100, 20.5, 180); shot('09-hammer-outline-and-ring', 45)
server('clear Tester')
for i, mob in enumerate(['zombie', 'husk', 'spider']): server(f'summon {mob} {74 + i * 2.5} 100 22 {{NoAI:1b,Silent:1b,PersistenceRequired:1b}}')
do(f'item player/0 {item("sword", 90, spirit="umbrella")}'); stand_at(76.5, 100, 28.5, 180, 5); do('wait 30')
server('tick rate 5', 'tick unfreeze'); do('wait 5', 'player tsukumogami call'); shot('09-storm', 10); shot('09-storm-2', 15)
server('kill @e[type=!player]', 'summon ravager 76.5 100 22 {NoAI:1b,Silent:1b,PersistenceRequired:1b}')
do(f'item player/0 {item("sword", 90, spirit="mirror")}', f'item worn/head {item("helmet", 90, spirit="umbrella")}', 'wait 20', 'player tsukumogami call')
shot('09-reflection', 20)
server('kill @e[type=!player]'); do(f'item player/0 {item("axe", 90, spirit="broom")}', 'wait 20', 'player tsukumogami call')
do('camera front'); shot('09-broom-ride', 20); do('camera first'); shot('09-broom-ride-first-person', 5)
server('tick rate 20', 'tick freeze', 'gamemode creative Tester', 'clear Tester'); do('gametime 1000')

# 10. The living book: what it says on its cover, the family album, a page with recipes, and the page that it doesn't like
begin('10')
def bookmark(number, name):
    """Without clicking on the page, which could follow a link."""
    do(f'mouse {2 * (165 + 14 + 26 * number + 12)} 164', 'click', 'mouse 640 600'); shot(name, 8)
for i, body in enumerate(RELICS): do(f'item player/{i} {item(body, 40)}')
server('tick unfreeze'); do('wait 5', 'player tsukumogami friendship stranger', 'wait 40')
server('advancement grant Tester through tsukumogami:book'); do('wait 80', 'press n'); shot('10-book-cover', 110)
do('press Return', 'wait 30'); bookmark(1, '10-book-family'); bookmark(6, '10-book-recipes'); do('press Right', 'press Right', 'press Right', 'press Right'); shot('10-book-upgrades', 8)
do('press Escape', 'wait 5'); server('tick freeze', 'clear Tester'); do('gametime 1000')

# 11. The machines from the living book
begin('11')
def machine(name, x, y, z, data=''):
    """Its front faces north."""
    plan = json.load(open(pathlib.Path(__file__).parents[2] / 'src/main/resources/tsukumogami/book_machines.json'))[name]
    row, middle = next((r, line.index('C')) for r, line in enumerate(plan['layers'][0]) if 'C' in line)
    for up, layer in enumerate(plan['layers']):
        for r, line in enumerate(layer):
            for c, letter in enumerate(line):
                if letter not in 'C.':
                    block = plan['blocks'][letter]
                    # The names are for the right half.
                    if c > middle: block = block.replace('=east', '=west')
                    server(f'setblock {x + middle - c} {y + up} {z + row - r} {block}')
    server(f"setblock {x} {y} {z} {plan['core']}[facing=north]{data}")
machine('tatara', 10, 100, 50, '{warmth:3600f,slots:{stacks:[{id:"minecraft:raw_iron",count:64},{},{},{},{},{},{},{},{},{id:"minecraft:charcoal",count:64}]}}')
machine('pounder', 20, 100, 50, '{slots:{stacks:[{id:"minecraft:raw_iron",count:64}]}}')
server('setblock 20 102 54 water', 'tick unfreeze', 'time set midnight'); stand_at(10.5, 101, 44.5, 0, 5); do('wait 60')
shot('11-tatara', 20); server('time set noon'); stand_at(15.5, 101, 48.5, -60, 5); shot('11-pounder', 60)
server('tick freeze'); do('gametime 1000')

# 12. A room with a rope, plaques and working cranes, and a plaque's screen
begin('12')
server('fill 31 99 41 43 99 51 oak_planks', 'fill 31 100 41 43 103 41 spruce_planks', 'fill 31 100 42 31 103 51 spruce_planks')
for x in (33, 36, 39):
    server(f'setblock {x} 100 42 chest[facing=south,type=right] strict', f'setblock {x + 1} 100 42 chest[facing=south,type=left] strict')
server('setblock 37 100 46 tsukumogami:yorishiro{rope:[I;32,100,42,42,103,50]}')
do('wait 2', 'item block/37,100,46/0 5 broom broom 90')
def plaque(x, z, sentence): server(f'setblock {x} 100 {z} tsukumogami:ema[facing=south]{{sentence:{sentence}}}')
always = 'conditions:[{id:"always"}]'
plaque(37, 47, '{action:{id:"sort"},target:{id:"everything"},' + always + '}')
plaque(34, 43, '{action:{id:"leave"},target:{id:"everything"},' + always + '}')
plaque(39, 43, '{action:{id:"bring"},target:{id:"these",fields:[["minecraft:bread","minecraft:string"]]},'
       'conditions:[{id:"fewer",fields:[64]},{id:"rain"}]}')
for i in range(18):
    kind = ['cobblestone', 'iron_ingot', 'oak_log', 'redstone', 'bone', 'dirt'][i * 5 % 6]
    server(f'item replace block {36 + i % 2} 100 42 container.{i} with {kind} 40')
stand_at(40.5, 101, 50.5, 150, 18); server('tick unfreeze'); do('wait 32'); server('tick freeze'); shot('12-cranes', 5)
do('open 39,100,43'); shot('12-plaque', 10); do('close', 'gametime 1000')

# 13. Rain and paper people, what a copy costs, and a reflection on its way out of the mirror
begin('13')
def workplace(x, z, spirit, *more):
    """Eleven blocks wide and long, open at the front, with a rope and a spirit in the middle."""
    server(f'fill {x} 99 {z} {x + 10} 99 {z + 10} spruce_planks', f'fill {x} 100 {z} {x + 10} 103 {z} stripped_spruce_wood',
           f'fill {x} 100 {z} {x} 103 {z + 10} stripped_spruce_wood', f'fill {x + 10} 100 {z} {x + 10} 103 {z + 10} stripped_spruce_wood')
    server(f'setblock {x + 5} 100 {z + 3} tsukumogami:yorishiro{{rope:[I;{x + 1},99,{z + 1},{x + 9},103,{z + 9}]{",".join(["", *more])}}}')
    do('wait 2', f'item block/{x + 5},100,{z + 3}/0 5 {spirit} {spirit} 90')
workplace(2, 44, 'umbrella')
server('fill 3 99 50 11 99 53 farmland[moisture=7]', 'fill 3 100 50 11 100 53 wheat[age=2]', 'setblock 3 100 46 chest[facing=south]',
       'item replace block 3 100 46 container.0 with bricks 64', 'fill 9 100 45 11 102 45 stone')
plaque(7, 48, '{action:{id:"rain"},target:{id:"every_plant"},' + always + '}')
server('setblock 10 101 46 tsukumogami:ema[facing=west]{sentence:{action:{id:"place",fields:["3"]},target:{id:"these_blocks",fields:[["minecraft:bricks"]]},' + always + '}}')
stand_at(7.5, 102, 56.5, 180, 20); server('tick unfreeze'); do('wait 70'); server('tick freeze'); shot('13-rain', 5)
workplace(20, 24, 'mirror', 'mirror:{items:{"minecraft:bone":300d,"minecraft:string":96d},creatures:{"minecraft:zombie":3,"minecraft:spider":1}}')
server('setblock 22 100 25 chest[facing=south]', 'item replace block 22 100 25 container.0 with diamond')
plaque(22, 26, '{action:{id:"copy"},target:{id:"one_item",fields:[["minecraft:diamond"]]},' + always + '}')
stand_at(25.5, 100, 29.6, 180, 32); server('tick unfreeze'); do('wait 25', 'open 22,100,26'); shot('13-copy', 25); do('close')
server('gamemode survival Tester', 'item replace entity Tester weapon.mainhand with diamond_sword[tsukumogami:copy={state:"cursed",creatures:["minecraft:cow","minecraft:spider"]}]')
do('wait 14', 'use', 'wait 25', 'mouse 489 457', 'click', 'wait 165'); shot('13-reflection', 0)
server('setblock 25 100 27 air', 'tick freeze', 'gamemode creative Tester', 'clear Tester'); do('gametime 1000')

# 14. A long way in the dark, and what is there after turning around
begin('14')
server('time set midnight', 'fill 28 159 2 32 163 60 deepslate_bricks hollow', *[f'setblock {29 + i % 2 * 2} 161 {4 + i * 5} wall_torch[facing={"west" if i % 2 else "east"}]' for i in range(11)])
do(f'item player/0 {item("lantern", 40)}'); stand_at(30.5, 160, 4.5, 0)
server('gamemode survival Tester', 'tick unfreeze'); do('wait 20', 'hold w', 'wait 80', 'release w', 'server execute as Tester run tsukumogami trigger follower')
do('wait 150'); shot('14-dark'); do('turn 180 10', 'wait 18', 'shot 14-behind', 'wait 80'); shot('14-lit')
server('tick freeze', 'gamemode creative Tester', 'clear Tester', 'fill 28 159 2 32 163 60 air', 'time set noon'); do('gametime 1000')

# Frame times with 20 items in frames and 10 full suits, first Minecraft's, then ours, twice
begin('speed')
server('kill @e[type=!player]', 'fill 4 100 9 16 104 9 stone_bricks', 'tick rate 20', 'tick unfreeze')
for i in range(20):
    x, y = 5 + i % 10, 103 - i // 10 * 2
    server(f'summon item_frame {x} {y} 10 {{Facing:3b,Fixed:1b,block_pos:[I;{x},{y},10],Tags:["show{i}"]}}')
for i in range(10): server(f'summon armor_stand {5.5 + i} 100 13 {{NoBasePlate:1b,Tags:["stand{i}"]}}')
stand_at(10, 100, 19, 180, 0)
def iron():
    for i in range(20): do(f"item tag/show{i}/mainhand minecraft:iron_{['pickaxe', 'axe', 'shovel', 'sword'][i % 4]}")
    for i in range(10):
        for piece, slot in PIECES.items(): do(f'item tag/stand{i}/{slot} minecraft:iron_{piece}')
def ours():
    for i in range(20): do(f"item tag/show{i}/mainhand {item(['pickaxe', 'axe', 'shovel', 'sword'][i % 4], 40)}")
    for i in range(10): dress(f'tag/stand{i}', suits[i % 4], 40)
do('hud')
for turn in range(2):
    iron(); do('wait 60', 'frames iron 7', 'shot speed-iron')
    ours(); do('wait 60', 'frames ours 7', 'shot speed-ours')
do('hud', f"item player/0 {item('pickaxe', 90, spirit='lantern')}", 'wait 10', 'orescan')

# A world to walk through. Turning around switches between iron gear and ours, with the same number of things in view.
begin('world')
def sign(x, y, z, facing, *lines):
    texts = ','.join('"' + line + '"' for line in lines)
    server(f'setblock {x} {y} {z} oak_wall_sign[facing={facing}]{{front_text:{{messages:[{texts}],has_glowing_text:1b,color:"white"}}}}')
def stand_with(name, x, z, yaw): server(f'summon armor_stand {x} 100 {z} {{NoBasePlate:1b,Rotation:[{yaw}f,0f],Tags:["{name}"]}}')
server('tick unfreeze', 'fill 4 100 9 16 104 9 stone_bricks', 'fill 4 100 31 16 104 31 stone_bricks')
for i in range(20):
    x, y, tool = 5 + i % 10, 103 - i // 10 * 2, ['pickaxe', 'axe', 'shovel', 'sword'][i % 4]
    server(f'summon item_frame {x} {y} 10 {{Facing:3b,Fixed:1b,block_pos:[I;{x},{y},10],Item:{{id:"minecraft:iron_{tool}"}}}}',
           f'summon item_frame {x} {y} 30 {{Facing:2b,Fixed:1b,block_pos:[I;{x},{y},30],Tags:["show{i}"]}}')
    do('wait 1', f'item tag/show{i}/mainhand {item(tool, 40)}')
for i in range(10):
    stand_with(f'iron{i}', 5.5 + i, 13, 0); stand_with(f'ours{i}', 5.5 + i, 27, 180); do('wait 1')
    for piece, slot in PIECES.items(): do(f'item tag/iron{i}/{slot} minecraft:iron_{piece}')
    dress(f'tag/ours{i}', suits[i % 4], 40)
server('setblock 10 99 20 gold_block', 'setworldspawn 10 100 20 180 0', 'gamerule respawn_radius 0')
sign(16, 102, 10, 'south', '1: Iron', 'Read the FPS (F3),', 'turn around', 'and read it again'); sign(4, 102, 30, 'north', '1: Spirit gear', 'Is the FPS much', 'lower than with', 'the iron gear?')

# Along the way east: ores, a tank, monsters behind a wall, the shrines, and a chest with gear for it all.
server('setblock 24 100 20 chest[facing=west]', 'fill 25 100 18 25 103 22 stone_bricks'); do('wait 2')
for i, gear in enumerate(['pickaxe', 'sword', 'helmet', 'chestplate', 'leggings', 'boots', 'lantern', 'broom']):
    do(f"item block/24,100,20/{i} {item(gear, 90, spirit='lantern')}")
sign(24, 102, 20, 'west', '2: Take it all', 'and wear the suit.', 'Do the faces look', 'right in hand?')
server('fill 32 100 4 44 106 10 stone')
for x, y, z, ore in [(35, 101, 9, 'coal'), (37, 102, 9, 'iron'), (38, 103, 9, 'gold'), (39, 101, 8, 'diamond'), (40, 102, 9, 'redstone'),
                     (41, 101, 9, 'emerald'), (36, 103, 9, 'lapis'), (38, 101, 10, 'copper')]: server(f'setblock {x} {y} {z} {ore}_ore')
sign(34, 102, 11, 'south', '3: Ores', 'Stand close with', 'the pickaxe. Glow:', '3 of 10 seconds')
server('fill 32 100 28 44 105 38 stone', 'fill 33 101 29 43 104 37 air', 'setblock 38 101 28 air', 'setblock 38 102 28 air',
       'setblock 38 100 27 stone_stairs[facing=south]', 'fill 33 101 34 43 104 34 stone')
for i, mob in enumerate(['zombie', 'skeleton', 'creeper', 'spider']):
    server(f'summon {mob} {34.5 + i * 2.3:.1f} 101 36 {{NoAI:1b,Silent:1b,PersistenceRequired:1b}}')
sign(40, 102, 27, 'north', '4: Monsters', 'Wear the helmet,', 'go in. You see them', 'behind the wall')
server('fill 50 100 14 58 105 24 glass', 'fill 51 100 15 57 104 23 water', 'setblock 32 100 20 tsukumogami:transfer_shrine',
       'setblock 32 100 18 tsukumogami:small_shrine', 'setblock 32 100 22 tsukumogami:small_shrine', 'setblock 36 100 20 stone_bricks', 'setblock 36 101 20 stone_bricks')
stand_with('wet', 54, 17.5, 90); stand_with('wet2', 54, 21.5, 90); do('wait 2')
dress('tag/wet', suits[1], 40); dress('tag/wet2', suits[3], 90)
do('item block/32,100,18/0 123 lantern lantern 40', 'item block/32,100,22/0 9 sword gold,wood,string none')
sign(35, 101, 20, 'west', '5: Shrines', 'Look at the middle.', 'Can you read', 'the wishes?')
sign(49, 102, 19, 'west', '6: Under water', 'Suits in the tank', 'and the sky above', 'when you dive')
server('tp Tester 10.5 100 20.5 180 0'); do('wait 40'); shot('world-iron')
server('tp Tester 10.5 100 20.5 0 0'); shot('world-ours', 30)
server('tp Tester 20.5 100 20.5 270 0'); shot('world-chest', 30)
server('tp Tester 30.5 101 20.5 270 0'); shot('world-shrines', 30)
do(f"item player/0 {item('pickaxe', 90, spirit='lantern')}", f"item worn/head {item('helmet', 90, spirit='lantern')}")
server('tp Tester 38.5 100 13 180 0'); do('wait 30', 'gametime 1000'); shot('world-ores')
server('tp Tester 38.5 101 30.5 0 0'); shot('world-monsters', 40)
server('tp Tester 38.5 100 22.5 0 0'); shot('world-room', 30)
server('tp Tester 46.5 101 19.5 270 0'); shot('world-tank', 30)
server('clear Tester', 'tp Tester 10.5 100 20.5 180 0', 'gamerule send_command_feedback true'); do('wait 20')

# 15. The way down to Kakuriyo, which takes 90 seconds, the square, and the way home. SPOILERS
begin('15')
server('tick unfreeze', 'clear Tester')
stand_at(8, 100, 20, 180)
do('wait 20', 'player tsukumogami kakuriyo first', 'player tsukumogami kakuriyo enter', 'wait 60')
for name, ticks in [('lanterns', 340), ('rooms', 420), ('deep', 480), ('end', 440)]: shot('15-fall-' + name, ticks)
shot('15-square', 260)
server('execute as Tester at @s run tp @s 15.5 64 -14.5 180 15'); shot('15-return-well', 60)
do('player tsukumogami kakuriyo leave'); shot('15-way-home', 45)
do('wait 160')
server('tick freeze')

begin('end')
do('quit')
chosen = sys.argv[1:] or [*'123456789', '10', '11', '12', '13', '14', '15']
print('\n'.join(line for name in ['start', *chosen, 'end'] for line in steps[name]))
