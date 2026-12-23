"""Local owner-side extraction for the pack builder; no audio/network requests."""
import sys,json,re
from pathlib import Path

def extract(path):
    if path.suffix.lower() in ('.lrc','.ttml','.dfxp','.xml','.srt','.vtt','.ass','.ssa','.txt','.mlx','.json'):
        if path.stat().st_size>1048576:raise ValueError('oversize')
        raw=path.read_bytes();return raw.decode('utf-16' if raw[:2] in (b'\xff\xfe',b'\xfe\xff') else 'utf-8-sig')
    from mutagen import File
    from mutagen.id3 import ID3
    tags=ID3(path) if path.suffix.lower()=='.mp3' else File(path).tags
    if isinstance(tags,ID3):
        for item in tags.getall('SYLT'):
            if item.format!=2 or item.type!=1:continue
            parts=[];last=-1
            for text,t in item.text:
                if t<last:raise ValueError('out-of-order timestamp')
                last=t;stamp=f'{t//60000:02d}:{t//1000%60:02d}.{t%1000:03d}'
                if not parts or text.startswith(('\n','\r')):parts.append(f'[{stamp}]')
                parts[-1]+=f'<{stamp}>'+text.strip('\r\n')
            if parts:return '\n'.join(parts)
        for item in tags.getall('USLT'):
            if item.text.strip():return item.text
    for name in ('syncedlyrics','lyrics','unsyncedlyrics','unsynchronisedlyrics','©lyr'):
        for k,v in (tags or {}).items():
            if k.lower()==name:return str(v[0] if isinstance(v,list) else v)
    raise ValueError('no supported lyrics')
if __name__=='__main__':
    for line in sys.stdin:
        r=json.loads(line);raw=extract(Path(r.pop('path')));r['raw']=raw
        r['kind']='ttml' if raw.lstrip().startswith('<') else ('syncedLyrics' if re.search(r'\[\d+:\d+',raw) else 'plainLyrics')
        print(json.dumps(r,ensure_ascii=False))
