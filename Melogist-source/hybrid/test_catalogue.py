from catalogue import *
with tempfile.TemporaryDirectory() as t:
    d=Path(t);os.environ['LYRICS_DIR']=t;m=d/'manifest.json';f=d/'delta.gz'
    def write(v,rows):
        f.write_bytes(gzip.compress(b''.join(json.dumps(r).encode()+b'\n' for r in rows)))
        m.write_text(json.dumps(dict(version=v,base=v-1,offlineRights=True,sha256=digest(f))))
    row=dict(video='abc',title='Test',artist='Demo',seconds=100,raw='hello',kind='plainLyrics')
    write(1,[row]);apply(d,m,f);old=active(d)
    e=dict(REQUEST_METHOD='GET',PATH_INFO='/search',QUERY_STRING='track_name=Test&artist_name=Demo');out=[]
    def call():return b''.join(application(e,lambda s,h:out.append((s,dict(h)))))
    assert json.loads(call())[0]['plainLyrics']=='hello';e['HTTP_IF_NONE_MATCH']=out[-1][1]['ETag'];assert call()==b'' and out[-1][0].startswith('304')
    for invalid in ('duplicate','hash','version'):
        write(3 if invalid=='version' else 2,[row,row] if invalid=='duplicate' else [row]);
        if invalid=='hash':f.write_bytes(b'broken')
        try:apply(d,m,f);raise AssertionError()
        except (ValueError,sqlite3.IntegrityError):pass
        assert active(d)==old
    write(2,[dict(row,raw='[00:01.00]hello',kind='syncedLyrics')]);apply(d,m,f);assert 'syncedLyrics' in json.loads(call())[0] and old.exists()
    write(3,[dict(video='abc',delete=True)]);apply(d,m,f);assert json.loads(call())==[]
    print('pack create, key lookup, ETag/304, duplicate/hash/version rollback, timed upgrade, delete passed')
