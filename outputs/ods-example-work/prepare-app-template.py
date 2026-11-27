from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED, ZIP_STORED
from xml.etree import ElementTree as E

root = Path(__file__).resolve().parents[2]
source = root/'outputs/document-generation-example/ui-test-report-example.ods'
destination = root/'backend/src/main/resources/documentgen/ui-test-template.ods'
ns = {'t':'urn:oasis:names:tc:opendocument:xmlns:table:1.0',
      'o':'urn:oasis:names:tc:opendocument:xmlns:office:1.0',
      'text':'urn:oasis:names:tc:opendocument:xmlns:text:1.0',
      'draw':'urn:oasis:names:tc:opendocument:xmlns:drawing:1.0',
      'm':'urn:oasis:names:tc:opendocument:xmlns:manifest:1.0'}
for prefix,uri in ns.items(): E.register_namespace({'t':'table','o':'office','m':'manifest'}.get(prefix,prefix),uri)
with ZipFile(source) as z: entries={n:z.read(n) for n in z.namelist()}
doc=E.fromstring(entries['content.xml'])
sheets={s.get('{'+ns['t']+'}name'):s for s in doc.findall('.//t:table',ns)}
def cell(sheet,r,c):
    row=sheets[sheet].findall('t:table-row',ns)[r-1]
    col=0
    for e in row:
        if e.tag not in ['{'+ns['t']+'}table-cell','{'+ns['t']+'}covered-table-cell']:continue
        col+=int(e.get('{'+ns['t']+'}number-columns-repeated','1'))
        if col>=c:return e
    raise ValueError((sheet,r,c))
def value(e,v):
    for a in list(e.attrib):
        if a.startswith('{'+ns['o']+'}') or a=='{'+ns['t']+'}formula':del e.attrib[a]
    for child in list(e):e.remove(child)
    e.set('{'+ns['o']+'}value-type','float' if isinstance(v,int) else 'string')
    if isinstance(v,int):e.set('{'+ns['o']+'}value',str(v))
    E.SubElement(e,'{'+ns['text']+'}p').text=str(v)
names=doc.find('.//o:spreadsheet',ns).find('t:named-expressions',ns)
if names is None:
    names=E.SubElement(doc.find('.//o:spreadsheet',ns),'{'+ns['t']+'}named-expressions')
def binding(name,sheet,address):
    E.SubElement(names,'{'+ns['t']+'}named-range',{
        '{'+ns['t']+'}name':name,
        '{'+ns['t']+'}cell-range-address':sheet+'.'+address.replace(':', ':'+sheet+'.'),
        '{'+ns['t']+'}base-cell-address':sheet+'.$A$1'})
binding('RUN_ID','보고서','$C$6:$H$6')
binding('SOURCE_NOTE','보고서','$A$8:$H$8')
binding('DURATION_TOTAL','보고서','$C$15')
for prefix,r in [('CASE_',12),('STEP_',13)]:
    for suffix,c in [('TOTAL','B'),('PASSED','C'),('FAILED','D'),('SKIPPED','E'),('OTHER','F')]:
        binding(prefix+suffix,'보고서',f'${c}${r}')
for r in [12,13]:
    for c in range(2,7):value(cell('보고서',r,c),0)
for r,c,v in [(2,1,'UI 테스트 결과 보고서'),(4,3,'프로젝트명'),(5,3,'작성자'),(5,7,'작성일'),(6,3,'실행 ID'),(8,1,'선택한 문서 데이터의 출처와 실행 결과가 입력됩니다.'),(11,6,'그 외'),(15,3,0),(22,1,''),(26,1,'연한 노랑은 직접 입력하는 영역입니다. 집계와 결과는 생성 시점의 스냅샷입니다. 재생성하면 최신 결과로 새 파일을 만듭니다.')]:value(cell('보고서',r,c),v)
for name in ['케이스','업무단계','실행상세']:
    sheet=sheets[name]
    rows=sheet.findall('t:table-row',ns)
    for row in rows[6:]:sheet.remove(row)
    for e in rows[5]:
        if e.tag=='{'+ns['t']+'}table-cell':value(e,'')
for name in ['증적']:
    sheet=sheets[name]
    for row in sheet.findall('t:table-row',ns)[17:]:sheet.remove(row)
    for row in sheet.findall('t:table-row',ns)[4:]:
        for e in row:
            if e.tag=='{'+ns['t']+'}table-cell':value(e,'')
value(cell('양식안내',3,1),'기본 양식을 다운로드해 수정한 뒤 문서 생성 메뉴의 양식 관리에서 새 버전으로 등록하세요.')
value(cell('양식안내',24,2),'반복표의 열 순서를 유지하세요. 이름 범위로 표 시작 위치·시트명을 찾습니다. 반복표 아래의 행은 생성 시 교체됩니다.')
value(cell('양식안내',34,2),'생성 화면에서 선택한 UI 테스트·예시·정적 문서의 스냅샷입니다. 집계는 생성 시 계산한 값입니다.')
for table in sheets.values():
    table.attrib.pop('{'+ns['t']+'}print-ranges',None)
manifest=E.fromstring(entries['META-INF/manifest.xml'])
for e in list(manifest):
    if e.get('{'+ns['m']+'}full-path','').startswith('media/'):manifest.remove(e)
for name in list(entries):
    if name.startswith('media/'):del entries[name]
entries['content.xml']=E.tostring(doc,encoding='utf-8',xml_declaration=True)
entries['META-INF/manifest.xml']=E.tostring(manifest,encoding='utf-8',xml_declaration=True)
with ZipFile(destination,'w') as z:
    for name,content in entries.items():z.writestr(name,content,compress_type=ZIP_STORED if name=='mimetype' else ZIP_DEFLATED)
print('Prepared editable application ODS template:', destination)
