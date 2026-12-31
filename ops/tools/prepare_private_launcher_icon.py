#!/usr/bin/env python3
"""Prepare launcher assets in a PRIVATE local test checkout; no upload or commit."""
import argparse, hashlib, io, json
from pathlib import Path
from PIL import Image, ImageDraw, ImageColor
DENSITIES = {"mdpi":48,"hdpi":72,"xhdpi":96,"xxhdpi":144,"xxxhdpi":192}
KINDS=("ic_launcher","ic_launcher_round","ic_launcher_foreground")
def variant(source, kind, size, bg):
    # Native raster density buckets; supersample masks, no source stretch/crop.
    n=size*4
    if kind == "ic_launcher_foreground":
        canvas=Image.new("RGBA",(n,n),(0,0,0,0))
        edge=int(n*.60); art=source.resize((edge,edge),Image.Resampling.LANCZOS)
        canvas.alpha_composite(art,((n-edge)//2,(n-edge)//2))
    elif kind == "ic_launcher_round":
        canvas=Image.new("RGBA",(n,n),bg); edge=int(n*.70)
        canvas.alpha_composite(source.resize((edge,edge),Image.Resampling.LANCZOS),((n-edge)//2,(n-edge)//2))
        mask=Image.new("L",(n,n));ImageDraw.Draw(mask).ellipse((0,0,n-1,n-1),fill=255);canvas.putalpha(mask)
    else:
        canvas=source.resize((n,n),Image.Resampling.LANCZOS)
        mask=Image.new("L",(n,n));ImageDraw.Draw(mask).rounded_rectangle((0,0,n-1,n-1),radius=round(n*.1),fill=255)
        canvas.putalpha(mask)
    out=io.BytesIO()
    canvas.resize((size,size),Image.Resampling.LANCZOS).save(out,"PNG",optimize=True)
    binary=out.getvalue()
    with Image.open(io.BytesIO(binary)) as result:
        assert result.size==(size,size) and result.mode=="RGBA"
        if kind=="ic_launcher_foreground":
            box=result.getchannel("A").getbbox()
            assert box and box[0]>=round(size*.18) and box[2]<=round(size*.82)
    return binary
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("image",type=Path,help="Local square PNG/JPEG, 512–4096 px. Do not commit the source.")
    parser.add_argument("--checkout",type=Path,default=Path("."),help="Private disposable Retro64 checkout")
    parser.add_argument("--background",default="#081A32",help="Adaptive background color #RRGGBB")
    parser.add_argument("--apply-private-test",action="store_true",help="Opt in to writing generated assets into private local checkout; default dry-run.")
    args=parser.parse_args()
    with Image.open(args.image) as im:
        assert im.format in ("PNG","JPEG"),"Use PNG or JPEG"
        assert im.width==im.height and 512<=im.width<=4096,"Use square input 512–4096 px, never crop/stretch"
        source=im.convert("RGBA")
    assert len(args.background)==7 and args.background[0]=="#"
    bg=ImageColor.getcolor(args.background,"RGBA")
    root=args.checkout.resolve()
    res=root/"app/src/main/res"
    if args.apply_private_test:
        assert (root/"app/build.gradle").is_file() and (res/"mipmap-anydpi-v26/ic_launcher.xml").is_file(),"Not the expected Retro64 Android checkout"
    checks=[]
    for density, size in DENSITIES.items():
        for kind in KINDS:
            native=size*108//48 if kind.endswith("foreground") else size
            path=res/("mipmap-"+density)/(kind+".png")
            data=variant(source,kind,native,bg)
            checks.append({"relative":str(path.relative_to(root)),"size":[native,native],"bytes":len(data),"sha256":hashlib.sha256(data).hexdigest()})
            if args.apply_private_test:
                assert path.parent.is_dir()
                path.write_bytes(data)
    if args.apply_private_test:
        (res/"values/ic_launcher_background.xml").write_text('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">'+args.background.upper()+'</color>\n</resources>\n')
    print(json.dumps({"dry_run":not args.apply_private_test,"source_size":source.size,"assets":checks},indent=2))
    if args.apply_private_test:
        print("Private local test assets generated. Do NOT git add/commit/push, share publicly or publish without the necessary rights. Build only isolated offline debug preview.")
if __name__=="__main__":main()
