"""All pictures of one run on two sheets: contact.py <run> <out prefix>"""
import os, pathlib, sys
from PIL import Image, ImageDraw
home = pathlib.Path(os.environ.get('COMPAT_HOME', '/home/user/compat'))
files = sorted((home / 'runs' / sys.argv[1] / 'screenshots').glob('*.png'))
for part in range(0, len(files), 12):
    sheet = Image.new('RGB', (1920, 1440))
    for i, file in enumerate(files[part:part + 12]):
        picture = Image.open(file).convert('RGB').resize((640, 360))
        ImageDraw.Draw(picture).text((6, 6), file.stem, fill='white', stroke_width=2, stroke_fill='black')
        sheet.paste(picture, (i % 3 * 640, i // 3 * 360))
    sheet.save(f'{sys.argv[2]}{part // 12}.jpg', quality=85)
