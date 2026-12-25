"""Сидячий мишка для «Колыбельки» из стоячего спрайта sc_teddy: ноги разведены вперёд, видны подошвы."""
from PIL import Image, ImageDraw, ImageFilter, ImageEnhance
import pathlib
ROOT=pathlib.Path(__file__).resolve().parents[2]
SRC=ROOT/'app/src/main/res/drawable-nodpi/sc_teddy.webp'
im=Image.open(SRC).convert('RGBA')
W,H=im.size
canvas=Image.new('RGBA',(520,520),(0,0,0,0))
ox,oy=(520-W)//2,20
# туловище без ступней: мягко срезаем низ
body=im.copy()
m=Image.new('L',im.size,0); d=ImageDraw.Draw(m)
d.rectangle((0,0,W,412),fill=255); d.ellipse((86,370,298,458),fill=255)
body.putalpha(Image.composite(im.getchannel('A'),Image.new('L',im.size,0),m.filter(ImageFilter.GaussianBlur(1.2))))
canvas.alpha_composite(body,(ox,oy))
def leg(side):
    box=(88,404,192,512) if side<0 else (192,404,298,512)
    piece=Image.new('RGBA',(220,220),(0,0,0,0))
    piece.alpha_composite(im.crop(box),(110-(box[2]-box[0])//2,62))
    piece=piece.resize((264,264),Image.LANCZOS)
    piece=piece.rotate(58*side,resample=Image.BICUBIC,center=(132,100))
    return piece
for side in (-1,1):
    p=leg(side)
    hip=(ox+W//2+side*66, oy+420)
    x,y=hip[0]-132,hip[1]-100
    canvas.alpha_composite(p,(x,y))
    # подушечка на подошве, смотрит на зрителя
    fx,fy=hip[0]+side*78, hip[1]+40
    pad=Image.new('RGBA',(150,150),(0,0,0,0)); g=ImageDraw.Draw(pad)
    g.ellipse((22,14,128,136),fill=(150,82,42,255))
    g.ellipse((27,19,123,131),fill=(184,106,56,255))
    g.ellipse((45,52,105,120),fill=(238,190,140,255))
    for k,(tx,ty) in enumerate(((44,40),(75,31),(106,40))):
        g.ellipse((tx-11,ty-11,tx+11,ty+11),fill=(238,190,140,255))
    pad=pad.rotate(-24*side,resample=Image.BICUBIC).filter(ImageFilter.GaussianBlur(0.6))
    canvas.alpha_composite(pad,(fx-75,fy-75))
canvas=canvas.crop(canvas.getbbox())
canvas.save(ROOT/'app/src/main/res/drawable-nodpi/sc_teddy_sit.webp',quality=92)
