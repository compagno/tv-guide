import subprocess, wave, struct, sys, time
import render2 as R
from render2 import S, D, TOTAL, FPS, W, H, P
# --- voice-over track (22050 Hz mono) ---
SRV = 22050
n = int((TOTAL + 1) * SRV)
buf = [0] * n
for i in range(7):
    w = wave.open(P + 'vo%d.wav' % i)
    data = struct.unpack('<%dh' % w.getnframes(), w.readframes(w.getnframes()))
    start = S[i] + (0.5 if i in (0, 6) else R.LEAD)
    off = int(start * SRV)
    for k, v in enumerate(data):
        buf[off + k] += v
out = wave.open(P + 'vo_track.wav', 'wb'); out.setnchannels(1); out.setsampwidth(2); out.setframerate(SRV)
out.writeframes(struct.pack('<%dh' % n, *[max(-32768, min(32767, v)) for v in buf])); out.close()
print('vo track ok', round(TOTAL, 2))
subprocess.check_call(['python', P + 'music.py', str(round(TOTAL + 1.0, 2))])
cmd = ['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', '%dx%d' % (W, H), '-r', str(FPS), '-i', '-',
       '-i', P + 'music.wav', '-i', P + 'vo_track.wav',
       '-filter_complex',
       '[2:a]aresample=44100,volume=1.7,asplit[vo1][vo2];[1:a]aresample=44100[m];'
       '[m][vo1]sidechaincompress=threshold=0.015:ratio=10:attack=15:release=500[md];[md]volume=0.5[mq];'
       '[mq][vo2]amix=inputs=2:duration=longest:normalize=0,volume=0.88,alimiter=limit=0.9[a]',
       '-map', '0:v', '-map', '[a]', '-c:v', 'libx264', '-preset', 'medium', '-crf', '18', '-pix_fmt', 'yuv420p',
       '-c:a', 'aac', '-b:a', '192k', '-t', str(round(TOTAL, 2)), '-movflags', '+faststart', P + 'Nudge-promo-v3.mp4']
pr = subprocess.Popen(cmd, stdin=subprocess.PIPE)
frames = int(TOTAL * FPS)
t0 = time.time()
for f in range(frames):
    pr.stdin.write(R.frame(f / FPS).tobytes())
    if f % 100 == 0:
        print(f, frames, round(time.time() - t0, 1), flush=True)
pr.stdin.close(); pr.wait()
print('DONE', round(time.time() - t0, 1))
