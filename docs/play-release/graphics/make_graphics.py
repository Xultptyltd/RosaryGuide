from PIL import Image, ImageDraw, ImageFont, ImageFilter
import os
R='/workspace/android/RosaryGuide-Android'
F=R+'/core/designsystem/src/main/res/font/'
ART=R+'/core/designsystem/src/main/res/drawable-nodpi/'
OUT=R+'/docs/play-release/graphics/'
P='/workspace/parity-refs/android/'
serif=lambda s: ImageFont.truetype(F+'newsreader_display.ttf', s)
sans=lambda s: ImageFont.truetype(F+'instrument_sans_regular.ttf', s)
sansm=lambda s: ImageFont.truetype(F+'instrument_sans_medium.ttf', s)
INK=(17,17,17); GREY=(110,110,115); BLUE=(10,92,255)

# Feature graphic 1024x500, RGB (no alpha)
fg=Image.new('RGB',(1024,500),(254,254,254))
art=Image.open(ART+'hero_glorious.webp').convert('RGB')
art=art.resize((540,540),Image.LANCZOS)
fg.paste(art,(1024-540+70,-30))
# soften the seam on the art's left edge
grad=Image.new('L',(220,500))
for x in range(220): ImageDraw.Draw(grad).line([(x,0),(x,500)],fill=int(255*(1-x/220)))
fg.paste(Image.new('RGB',(220,500),(254,254,254)),(1024-540+70,0),grad)
d=ImageDraw.Draw(fg)
d.text((64,150),'Rosary Guide',font=serif(88),fill=INK)
d.text((68,262),'Today\u2019s mysteries, bead by bead',font=sans(32),fill=GREY)
d.text((68,322),'In English, Latin, or both',font=sansm(26),fill=BLUE)
fg.save(OUT+'feature-graphic-1024x500.png',optimize=True)

# Phone screenshots 1440x2560 (9:16), RGB
W,H=1440,2560
def shot(src,title,sub,dark,out):
    bg=(11,11,12) if dark else (244,244,245)
    ink=(245,245,247) if dark else INK
    grey=(160,160,166) if dark else GREY
    c=Image.new('RGB',(W,H),bg); d=ImageDraw.Draw(c)
    tf=serif(104); sf=sans(46)
    tw=d.textlength(title,font=tf); d.text(((W-tw)/2,170),title,font=tf,fill=ink)
    sw=d.textlength(sub,font=sf); d.text(((W-sw)/2,320),sub,font=sf,fill=grey)
    im=Image.open(P+src).convert('RGB')
    ph=1960; pw=int(im.width*ph/im.height)
    im=im.resize((pw,ph),Image.LANCZOS)
    x=(W-pw)//2; y=H-ph-110
    r=64
    mask=Image.new('L',(pw,ph),0); ImageDraw.Draw(mask).rounded_rectangle([0,0,pw-1,ph-1],r,fill=255)
    sh=Image.new('L',(W,H),0); ImageDraw.Draw(sh).rounded_rectangle([x,y+18,x+pw,y+ph+18],r,fill=110 if not dark else 0)
    sh=sh.filter(ImageFilter.GaussianBlur(36))
    c.paste(Image.new('RGB',(W,H),(0,0,0)),(0,0),sh)
    frame=Image.new('RGB',(pw+24,ph+24),(30,30,32) if not dark else (58,58,62))
    fm=Image.new('L',(pw+24,ph+24),0); ImageDraw.Draw(fm).rounded_rectangle([0,0,pw+23,ph+23],r+12,fill=255)
    c.paste(frame,(x-12,y-12),fm)
    c.paste(im,(x,y),mask)
    c.save(OUT+'screenshots/'+out,optimize=True)

shots=[
 ('dec14/dec14-home-streak4-light.png','Today\u2019s mysteries','Already chosen for each day',False,'01-today.png'),
 ('pray-opening-light.png','Bead by bead','The prayers in order, your place kept',False,'02-pray.png'),
 ('mystery-detail-sheet-light.png','Rest on each mystery','Scripture, its fruit and a sculpted image',False,'03-mystery.png'),
 ('feasts-light.png','Feasts of the year','Marian and liturgical feasts',False,'04-feasts.png'),
 ('complete-light.png','A word from the saints','To close your prayer',False,'05-complete.png'),
 ('dec14/dec14-home-advent-streak4-dark.png','Day and night','A calm screen for evening prayer',True,'06-night.png'),
]
for s in shots: shot(*s)
print('ok')
