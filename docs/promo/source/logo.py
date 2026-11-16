from PIL import Image, ImageDraw
im=Image.open('C:/dev/demo-work/y1.png').convert('RGB')
c=im.crop((330,990,750,1410)).convert('RGBA'); m=Image.new('L',(420,420),0); ImageDraw.Draw(m).ellipse((0,0,419,419),fill=255)
c.putalpha(m); c.save('logo.png'); print(c.size)
