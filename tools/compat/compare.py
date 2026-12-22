"""How much each picture differs from the same one in the reference run: compare.py <reference> <run>...

Prints the share of pixels that differ clearly, and saves a picture that shows where."""
import os, pathlib, sys
from PIL import Image, ImageChops
home = pathlib.Path(os.environ.get('COMPAT_HOME', '/home/user/compat')) / 'runs'
reference, *runs = sys.argv[1:]
print(f'{"":32}' + ''.join(f'{r[:12]:>13}' for r in runs))
for file in sorted((home / reference / 'screenshots').glob('*.png')):
    a = Image.open(file).convert('RGB'); row = f'{file.stem:32}'
    for run in runs:
        other = home / run / 'screenshots' / file.name
        if not other.exists(): row += f'{"missing":>13}'; continue
        r, g, b = ImageChops.difference(a, Image.open(other).convert('RGB')).split()
        mask = ImageChops.lighter(ImageChops.lighter(r, g), b).point(lambda v: 255 if v > 24 else 0)
        (home / run / 'diff').mkdir(exist_ok=True); mask.save(home / run / 'diff' / file.name)
        row += f'{100 * mask.histogram()[255] / (a.width * a.height):12.2f}%'
    print(row)
