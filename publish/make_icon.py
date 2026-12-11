from PIL import Image
import random, sys
N=32; random.seed(7)
# biomas: (color base, variacion)
B=[((94,157,52),"pasto"),((219,207,163),"desierto"),((240,248,255),"nieve"),((48,95,196),"oceano"),((240,160,190),"cerezo"),((40,110,40),"jungla"),((170,90,50),"badlands")]
seeds=[(5,6,0),(22,5,1),(13,14,4),(4,24,3),(27,18,2),(15,27,5),(26,28,6),(12,3,3)]
img=Image.new("RGBA",(N,N),(0,0,0,0)); px=img.load()
def col(c,k):
    r=random.random(); f=0.88 if r<0.2 else (1.08 if r<0.35 else 1.0)
    return tuple(max(0,min(255,int(v*f))) for v in c)+(255,)
for y in range(N):
    for x in range(N):
        # distorsion leve para fronteras naturales
        wx=x+((x*7+y*13)%5-2)*0.4; wy=y+((x*11+y*5)%5-2)*0.4
        s=min(seeds,key=lambda s:(s[0]-wx)**2+(s[1]-wy)**2)
        px[x,y]=col(B[s[2]][0],s[2])
# marco redondeado
for y in range(N):
    for x in range(N):
        e=min(x,y,N-1-x,N-1-y)
        corner=(min(x,N-1-x)<2 and min(y,N-1-y)<2) and not (min(x,N-1-x)==1 and min(y,N-1-y)==1)
        if corner: px[x,y]=(0,0,0,0)
        elif e==0 or (min(x,N-1-x)==1 and min(y,N-1-y)==1): px[x,y]=(30,30,30,255)
# signo + con contorno, abajo a la derecha
cx,cy,L,W=23,23,6,2
def plus(x,y):
    return (abs(x-cx+0.5)<=W/2+0.01 and abs(y-cy+0.5)<=L) or (abs(y-cy+0.5)<=W/2+0.01 and abs(x-cx+0.5)<=L)
pts=[(x,y) for y in range(N) for x in range(N) if plus(x,y)]
S=set(pts)
for x,y in pts:
    for dx in (-1,0,1):
        for dy in (-1,0,1):
            q=(x+dx,y+dy)
            if q not in S and 0<q[0]<N-1 and 0<q[1]<N-1: px[q]=(30,30,30,255)
for x,y in pts: px[x,y]=(255,215,64,255) if (x+y)%7 else (255,190,40,255)
img.resize((128,128),Image.NEAREST).save(sys.argv[1])
img.resize((512,512),Image.NEAREST).save(sys.argv[2])
