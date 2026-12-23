from extract import extract,Path
import tempfile
from mutagen.id3 import ID3,USLT,SYLT
with tempfile.TemporaryDirectory() as t:
    p=Path(t)/'fixture.mp3';d=ID3();d.add(USLT(encoding=3,lang='eng',desc='',text='test lyric'));d.save(p);assert extract(p)=='test lyric'
    d.add(SYLT(encoding=3,lang='eng',format=2,type=1,desc='',text=[('one ',1200),('two',1500)]));d.save(p);assert extract(p)=='[00:01.200]<00:01.200>one <00:01.500>two'
    for enc in ('utf-16','utf-8-sig'):
        f=Path(t)/'x.lrc';f.write_text('ਪੰਜਾਬੀ',encoding=enc);assert extract(f)=='ਪੰਜਾਬੀ'
print('ID3 USLT, millisecond SYLT, UTF-16 and UTF-8 BOM passed')
