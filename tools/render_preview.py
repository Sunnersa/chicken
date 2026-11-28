import csv, math, collections
from PIL import Image, ImageDraw, ImageFont
data = collections.defaultdict(list)
for r in csv.reader(open('/home/claude/preview.csv')):
    data[r[0]].append((float(r[1]),float(r[2]),float(r[3]),float(r[4]),int(r[5]) & 0xFFFFFFFF))

W,H,S = 300,360,150  # panel size, px per block
def panel(name, theta_deg, title, cx=0.0, scale=S, ground_y=0.0):
    img = Image.new('RGB',(W,H),(150,190,235)); d = ImageDraw.Draw(img)
    d.rectangle([0,H-60,W,H],fill=(95,140,70))
    th = math.radians(theta_deg); st, ct = math.sin(th), math.cos(th)
    pts = []
    for x,y,z,sz,c in data[name]:
        sx = x*ct - z*st; dep = x*st + z*ct
        pts.append((dep,sx,y,sz,c))
    pts.sort()
    for dep,sx,y,sz,c in pts:
        px = W/2 + (sx-cx)*scale; py = H-60 - y*scale
        r = max(1.5, sz*scale*0.75)
        d.rectangle([px-r,py-r,px+r,py+r], fill=((c>>16)&255,(c>>8)&255,c&255))
    d.text((6,4), title, fill=(0,0,0))
    return img

def sheet(panels, cols, fn):
    rows = (len(panels)+cols-1)//cols
    out = Image.new('RGB',(cols*W,rows*H))
    for i,p in enumerate(panels): out.paste(p,((i%cols)*W,(i//cols)*H))
    out.save(fn)

sheet([
 panel('idle',0,'idle - front'),
 panel('idle',90,'idle - side'),
 panel('walk',90,'walking - side'),
 panel('sprint',90,'sprinting - side'),
 panel('crouch',90,'crouching - side'),
 panel('fall',0,'falling - front'),
 panel('swim_human',90,'swimming (human form forced)'),
 panel('sit_boat',90,'riding boat (seated)'),
], 4, 'docs/sheet_poses.png')

sheet([
 panel('cube',35,'cube form (grass block)'),
 panel('sphere',0,'sphere form'),
 panel('boat',35,'boat form (auto when swimming)'),
 panel('swarm',0,'swarm form'),
], 4, 'docs/sheet_forms.png')

sheet([panel('morph%d'%i,20,'morph t=%.1fs'%t) for i,t in enumerate([0,0.2,0.4,0.7,1.2])], 5, 'docs/sheet_morph.png')
