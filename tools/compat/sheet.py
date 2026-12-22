"""Puts the pictures of several runs side by side: sheet.py out.jpg <picture name> <run> <run>..."""
import os, pathlib, sys
from PIL import Image, ImageDraw
home = pathlib.Path(os.environ.get('COMPAT_HOME', '/home/user/compat'))
out, name, *runs = sys.argv[1:]
pictures = [Image.open(home / 'runs' / r / 'screenshots' / f'{name}.png').convert('RGB') for r in runs]
columns = min(2, len(pictures)); w, h = 960, 540
sheet = Image.new('RGB', (columns * w, -(-len(pictures) // columns) * h))
for i, (run, picture) in enumerate(zip(runs, pictures)):
    picture = picture.resize((w, h), Image.LANCZOS); ImageDraw.Draw(picture).text((8, 8), run, fill='white', stroke_width=2, stroke_fill='black')
    sheet.paste(picture, (i % columns * w, i // columns * h))
sheet.save(out, quality=88)
