"""Owner-controlled, offline-permitted material only. No third-party fetching or credentials."""
import gzip,hashlib,json,os,sqlite3,sys,tempfile,shutil,unicodedata,re
from pathlib import Path
from urllib.parse import parse_qs
from contextlib import closing

def digest(path):
    with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()

def key(s):return ' '.join(unicodedata.normalize('NFC',s).casefold().split())

def active(folder):
    h=(folder/'current').read_text().strip()
    if not re.fullmatch('[0-9a-f]{64}',h):raise ValueError('bad pointer')
    return folder/(h+'.sqlite')

def apply(folder,manifest,delta):
    folder.mkdir(exist_ok=True,parents=True)
    meta=json.loads(manifest.read_text())
    if meta.get('offlineRights') is not True or digest(delta)!=meta['sha256']:raise ValueError('rights/hash')
    with tempfile.TemporaryDirectory(dir=folder) as work:
        tmp=Path(work)/'next.sqlite'
        if (folder/'current').exists():
            prev=active(folder)
            if digest(prev)!=prev.stem:raise ValueError('bad base')
            shutil.copyfile(prev,tmp)
        with closing(sqlite3.connect(tmp)) as db,db:
            v=db.execute('pragma user_version').fetchone()[0]
            if v!=meta['base'] or meta['version']!=v+1:raise ValueError('out of order')
            db.execute('create table if not exists tracks(id integer primary key,video text unique not null,title text,artist text,album text,seconds real,raw text,kind text,k text)')
            db.execute('create index if not exists title_idx on tracks(k)')
            db.execute('create temp table seen(video text primary key)')
            total=0
            with gzip.open(delta) as f:
                while line:=f.readline(600001):
                    total+=len(line)
                    if len(line)>600000 or total>128*1024**2:raise ValueError('oversize')
                    row=json.loads(line);vid=row['video']
                    if not re.fullmatch('[A-Za-z0-9_-]{1,128}',vid):raise ValueError('video')
                    db.execute('insert into seen values(?)',(vid,))
                    if row.get('delete') is True:db.execute('delete from tracks where video=?',(vid,));continue
                    if row['kind'] not in ('plainLyrics','syncedLyrics','ttml') or not 0<row['seconds']<86400 or not row['raw'].strip() or len(row['raw'].encode())>524288:raise ValueError('invalid track')
                    if not all(isinstance(row[x],str) and 0<len(row[x])<=512 for x in ('title','artist')):raise ValueError('invalid metadata')
                    db.execute('insert into tracks(video,title,artist,album,seconds,raw,kind,k) values(?,?,?,?,?,?,?,?) on conflict(video) do update set title=excluded.title,artist=excluded.artist,album=excluded.album,seconds=excluded.seconds,raw=excluded.raw,kind=excluded.kind,k=excluded.k',(vid,row['title'],row['artist'],row.get('album'),row['seconds'],row['raw'],row['kind'],key(row['title'])))
            db.execute('pragma user_version='+str(v+1))
            if db.execute('pragma integrity_check').fetchone()!=('ok',):raise ValueError('integrity')
        h=digest(tmp);os.replace(tmp,folder/(h+'.sqlite'));p=Path(work)/'pointer';p.write_text(h);os.replace(p,folder/'current')

def application(env,start):
    def send(status,body=b'',headers=None):
        start(status,[('Content-Type','application/json'),('Content-Length',str(len(body)))]+(headers or []));return [body]
    if env.get('REQUEST_METHOD')!='GET' or env.get('PATH_INFO')!='/search':return send('404 Not Found')
    if len(env.get('QUERY_STRING',''))>8192:return send('400 Bad Request')
    try:
        q=parse_qs(env['QUERY_STRING'],max_num_fields=8);title=key(q['track_name'][0]);artist=key(q['artist_name'][0])
    except (KeyError,ValueError):return send('400 Bad Request')
    path=active(Path(os.environ['LYRICS_DIR']))
    tag='"'+hashlib.sha256((path.stem+'\n'+env['QUERY_STRING']).encode()).hexdigest()+'"'
    headers=[('ETag',tag),('X-Lyrics-Offline','allowed'),('Cache-Control','private')]
    if env.get('HTTP_IF_NONE_MATCH')==tag:return send('304 Not Modified',headers=headers)
    rows=[];size=0
    with closing(sqlite3.connect(path.resolve().as_uri()+'?mode=ro&immutable=1',uri=True)) as db:
        for idx,name,by,album,dur,kind,raw in db.execute('select id,title,artist,album,seconds,kind,raw from tracks where k=? limit 60',(title,)):
            if key(by)!=artist:continue
            chunk=json.dumps(dict(id=idx,name=name,artistName=by,albumName=album,duration=dur,instrumental=False,**{kind:raw}),ensure_ascii=False).encode()
            if size+len(chunk)>1000000:break
            rows.append(chunk);size+=len(chunk)+1
    return send('200 OK',b'['+b','.join(rows)+b']',headers)
if __name__=='__main__':apply(*map(Path,sys.argv[1:]))
