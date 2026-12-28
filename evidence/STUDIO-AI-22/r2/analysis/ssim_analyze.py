import sys, math
import numpy as np
from PIL import Image

W = 8
C1 = (0.01 * 255) ** 2
C2 = (0.03 * 255) ** 2

def luma(path):
    im = Image.open(path).convert('RGB')
    a = np.asarray(im, dtype=np.float64)
    y = 0.299 * a[..., 0] + 0.587 * a[..., 1] + 0.114 * a[..., 2]
    return y

def ssim_map(a, b):
    H, Wd = a.shape
    h = H // W * W
    w = Wd // W * W
    a = a[:h, :w]
    b = b[:h, :w]
    A = a.reshape(h // W, W, w // W, W).transpose(0, 2, 1, 3).reshape(h // W, w // W, W * W)
    B = b.reshape(h // W, W, w // W, W).transpose(0, 2, 1, 3).reshape(h // W, w // W, W * W)
    mA = A.mean(-1); mB = B.mean(-1)
    dA = A - mA[..., None]; dB = B - mB[..., None]
    vA = (dA * dA).mean(-1); vB = (dB * dB).mean(-1); cov = (dA * dB).mean(-1)
    return ((2 * mA * mB + C1) * (2 * cov + C2)) / ((mA * mA + mB * mB + C1) * (vA + vB + C2))

def main(ref, act, label):
    a = luma(ref); b = luma(act)
    if a.shape != b.shape:
        b = np.asarray(Image.fromarray(b.astype(np.uint8)).resize((a.shape[1], a.shape[0])), dtype=np.float64)
    s = ssim_map(a, b)
    print(f'=== {label}: ssim={s.mean():.4f} (windows={s.size})')
    # row band summary (per 100px bands)
    rows, cols = s.shape
    for band in range(0, rows, max(1, rows // 9)):
        part = s[band:band + max(1, rows // 9)]
        print(f'  rows y={band*W:4d}-{(band+max(1, rows // 9))*W:4d}: mean={part.mean():.4f} bad(<0.5)={100*(part<0.5).mean():.1f}%')
    # columns thirds
    for i in range(3):
        part = s[:, cols*i//3:cols*(i+1)//3]
        print(f'  col x={i*cols//3*W}-{(i+1)*cols//3*W}: mean={part.mean():.4f}')
    bad = (s < 0.5)
    print(f'  bad windows: {100*bad.mean():.1f}%  verybad(<0.2): {100*(s<0.2).mean():.1f}%')
    # save heatmap
    hm = np.clip((s - 0.0) * 255, 0, 255).astype(np.uint8)
    Image.fromarray(hm).resize((cols * 4, rows * 4), Image.NEAREST).save(f'D:/dev/ddsoft-oa-service/evidence/STUDIO-AI-22/r2/analysis/{label}-ssimmap.png')

if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2], sys.argv[3])
