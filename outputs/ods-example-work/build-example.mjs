import fs from 'node:fs/promises';
import assert from 'node:assert/strict';
import { Workbook, SpreadsheetFile } from '@oai/artifact-tool';

const dir = new URL('.', import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1');
const wb = Workbook.create();
const names = ['보고서','케이스','업무단계','증적','실행상세','양식안내'];
const sheets = Object.fromEntries(names.map(name=>[name,wb.worksheets.add(name)]));
const gold='#B89A60', ink='#30362F', muted='#657060', light='#F2F3EF', input='#FFF0CA';
function write(s,cell,value){s.getRange(cell).values=[[value]];}
function merge(s,range,text,fill){s.getRange(range).merge();s.getRange(range.split(':')[0]).values=[[text]];if(fill)s.getRange(range).format.fill=fill;}
function title(s,text,end,subtitle){merge(s,`A2:${end}2`,text);s.getRange(`A2:${end}2`).format.font={name:'Malgun Gothic',size:16,bold:true,color:ink};s.getRange(`A2:${end}2`).format.rowHeight=32;s.getRange(`A2:${end}2`).format.borders={bottom:{style:'thin',color:gold}};if(subtitle){merge(s,`A3:${end}3`,subtitle);s.getRange(`A3:${end}3`).format.font={name:'Malgun Gothic',size:10,color:muted};s.getRange(`A3:${end}3`).format.rowHeight=30;}}
function header(s,range,values){s.getRange(range).values=[values];s.getRange(range).format={fill:ink,font:{name:'Malgun Gothic',size:10,bold:true,color:'#FFFFFF'},wrapText:true,horizontalAlignment:'center',verticalAlignment:'center',rowHeight:34};}
for(const s of Object.values(sheets)){s.showGridLines=false;s.getRange('A1:L45').format.font={name:'Malgun Gothic',size:10,color:ink};s.getRange('A1:L45').format.verticalAlignment='center';s.getRange('A1:L45').format.rowHeight=24;s.getRange('A1:L45').format.columnWidth=16;}
const report=sheets['보고서'];
title(report,'UI 테스트 결과 보고서','H');
merge(report,'A4:B4','프로젝트');merge(report,'C4:H4','대시보드',input);
merge(report,'A5:B5','작성자');merge(report,'C5:E5','홍길동',input);write(report,'F5','작성일');merge(report,'G5:H5',new Date('2026-11-27T00:00:00Z'),input);report.getRange('G5').setNumberFormat('yyyy-mm-dd');
merge(report,'A6:B6','실행 ID');merge(report,'C6:H6','DEMO-20261127-001');
merge(report,'A8:H8','샘플 결과입니다. 실제 테스트를 실행해 수집한 데이터가 아닙니다.',light);
merge(report,'A10:H10','케이스와 업무 단계 집계');report.getRange('A10:H10').format.font.bold=true;
header(report,'A11:F11',['집계 기준','전체','성공','실패','건너뜀','미검증']);
write(report,'A12','케이스');write(report,'A13','업무 단계');
report.getRange('B12').formulas=[["=COUNTA('케이스'!A6:A205)"]];
report.getRange('B13').formulas=[["=COUNTA('업무단계'!C6:C205)"]];
for(const [col,state] of [['C','성공'],['D','실패'],['E','건너뜀'],['F','미검증']]){
 report.getRange(`${col}12`).formulas=[[`=COUNTIFS('케이스'!D6:D205,"${state}")`]];
 report.getRange(`${col}13`).formulas=[[`=COUNTIFS('업무단계'!G6:G205,"${state}")`]];
}
write(report,'A15','단계 소요 합계(ms)');report.getRange('C15').formulas=[["=SUM('업무단계'!H6:H205)"]];
report.getRange('B12:F13').setNumberFormat('#,##0');report.getRange('C15').setNumberFormat('#,##0');
merge(report,'A17:H17','테스트 목적');report.getRange('A17:H17').format.font.bold=true;
merge(report,'A18:H19','로그인 화면 표시, 정상 로그인, 로그아웃 흐름을 점검한다. 이 문구는 양식의 고정 내용으로 직접 수정할 수 있습니다.');report.getRange('A18:H19').format.wrapText=true;
merge(report,'A21:H21','검토 의견');report.getRange('A21:H21').format.font.bold=true;
merge(report,'A22:H24','여기에 검토 의견과 조치 내용을 입력하세요.',input);report.getRange('A22:H24').format.wrapText=true;
merge(report,'A26:H27','연한 노랑은 직접 입력하는 영역입니다. 결과표는 예시 원본이며 집계는 수식입니다. 데이터 행은 6~205행까지 집계하며, 범위를 늘릴 때는 수식도 확장하세요.');report.getRange('A26:H27').format.wrapText=true;

const cases=sheets['케이스'];title(cases,'테스트 케이스','H','각 케이스 결과와 시간은 업무단계의 데이터로 계산합니다.');
const caseWidths=[15,24,44,14,13,15,17,30];caseWidths.forEach((w,i)=>cases.getRangeByIndexes(0,i,25,1).format.columnWidth=w);
header(cases,'A5:H5',['케이스 ID','제목','사전 조건','결과','업무 단계 수','검증 수','소요 합계(ms)','검토 의견']);
cases.getRange('A6:C7').values=[['TC-001','정상 로그인','사용 가능한 테스트 계정이 존재한다.'],['TC-002','로그아웃','정상 로그인 상태이다.']];
for(let r=6;r<=7;r++){
 cases.getRange(`D${r}`).formulas=[[`=IF(COUNTIFS('업무단계'!A$6:A$205,A${r},'업무단계'!G$6:G$205,"실패")>0,"실패",IF(COUNTIFS('업무단계'!A$6:A$205,A${r},'업무단계'!G$6:G$205,"건너뜀")=E${r},"건너뜀",IF(COUNTIFS('업무단계'!A$6:A$205,A${r},'업무단계'!G$6:G$205,"미검증")>0,"미검증","성공")))`]];
 cases.getRange(`E${r}`).formulas=[[`=COUNTIFS('업무단계'!A$6:A$205,A${r})`]];
 cases.getRange(`F${r}`).formulas=[[`=SUMIFS('업무단계'!K$6:K$205,'업무단계'!A$6:A$205,A${r})`]];
 cases.getRange(`G${r}`).formulas=[[`=SUMIFS('업무단계'!H$6:H$205,'업무단계'!A$6:A$205,A${r})`]];
}
write(cases,'H6','로그인 완료 검증 실패');write(cases,'H7','앞 케이스 실패로 미실행');cases.getRange('A6:H7').format.wrapText=true;cases.getRange('A6:H7').format.rowHeight=58;cases.getRange('E6:G7').setNumberFormat('#,##0');cases.freezePanes.freezeRows(5);

const steps=sheets['업무단계'];title(steps,'업무 단계와 증적 연결','K','보고용 스크린샷이 업무 단계의 끝입니다. 검증 실패 시 자동 실패 이미지를 연결합니다.');
const stepWidths=[15,8,17,25,38,40,13,16,16,24,10];stepWidths.forEach((w,i)=>steps.getRangeByIndexes(0,i,25,1).format.columnWidth=w);
header(steps,'A5:K5',['케이스 ID','순서','단계 ID','단계 제목','기대 결과','실제 검증 결과','결과','소요 합계(ms)','실행 동작 범위','증적 ID','검증 수']);
steps.getRange('A6:K8').values=[
 ['TC-001',1,'LOGIN-01','로그인 화면 확인','사용자명 입력란이 표시된다.','assert_visible(label=사용자명) 성공','성공',null,'1~3','EV-001',1],
 ['TC-001',2,'LOGIN-02','정상 로그인 확인','로그인 완료 문구가 표시된다.','로그인 완료 요소를 10초 안에 찾지 못함','실패',null,'4~8','EV-002',1],
 ['TC-002',1,'LOGOUT-01','로그아웃 확인','로그인 화면으로 돌아온다.','앞 케이스 실패로 실행하지 않음','건너뜀',null,'9~11','없음',0]
];
for(let r=6;r<=8;r++)steps.getRange(`H${r}`).formulas=[[`=SUMIFS('실행상세'!H$6:H$505,'실행상세'!C$6:C$505,C${r})`]];
steps.getRange('A6:K8').format.wrapText=true;steps.getRange('A6:K8').format.rowHeight=76;steps.getRange('H6:H8').setNumberFormat('#,##0');steps.freezePanes.freezeRows(5);

const actions=sheets['실행상세'];title(actions,'실행 동작 상세','J','예시 원본 데이터입니다. 비밀번호와 입력값은 보고서에 포함하지 않았습니다.');
const actionWidths=[8,15,17,19,32,13,16,16,28,37];actionWidths.forEach((w,i)=>actions.getRangeByIndexes(0,i,30,1).format.columnWidth=w);
header(actions,'A5:J5',['번호','케이스 ID','업무 단계 ID','action','대상','결과','검증 판정','소요 시간(ms)','증적 파일','오류 / 비고']);
actions.getRange('A6:J16').values=[
 [1,'TC-001','LOGIN-01','goto','/login','성공','해당 없음',400,'','페이지 이동'],
 [2,'TC-001','LOGIN-01','assert_visible','사용자명','성공','성공',200,'','입력란 표시 검증'],
 [3,'TC-001','LOGIN-01','screenshot','로그인 화면 확인','성공','해당 없음',150,'003-screenshot.png','보고용 스크린샷'],
 [4,'TC-001','LOGIN-02','fill','사용자명','성공','해당 없음',120,'','입력값 생략'],
 [5,'TC-001','LOGIN-02','fill','비밀번호','성공','해당 없음',100,'','입력값 생략'],
 [6,'TC-001','LOGIN-02','click','로그인 버튼','성공','해당 없음',130,'','버튼 클릭'],
 [7,'TC-001','LOGIN-02','assert_visible','로그인 완료','실패','실패',10000,'failure.png','제한 시간 10초 초과'],
 [8,'TC-001','LOGIN-02','screenshot','정상 로그인 확인','건너뜀','미실행',0,'','7번 실패로 미실행'],
 [9,'TC-002','LOGOUT-01','click','로그아웃 버튼','건너뜀','미실행',0,'','앞 케이스 실패로 미실행'],
 [10,'TC-002','LOGOUT-01','assert_visible','사용자명','건너뜀','미실행',0,'','앞 케이스 실패로 미실행'],
 [11,'TC-002','LOGOUT-01','screenshot','로그아웃 확인','건너뜀','미실행',0,'','앞 케이스 실패로 미실행']
];
actions.getRange('A6:J16').format.rowHeight=38;actions.getRange('A6:J16').format.wrapText=true;actions.getRange('H6:H16').setNumberFormat('#,##0');actions.freezePanes.freezeRows(5);

const evidence=sheets['증적'];title(evidence,'스크린샷 증적','H','삽입된 이미지는 양식 설명을 위한 예시 이미지입니다. 실제 실행 화면이 아닙니다.');
for(const [row,label,file,img] of [[5,'EV-001 / TC-001 / LOGIN-01 / 보고용 촬영','003-screenshot.png','evidence-login.png'],[20,'EV-002 / TC-001 / LOGIN-02 / 자동 실패 촬영','failure.png','evidence-failure.png']]){
 merge(evidence,`A${row}:H${row}`,label,light);merge(evidence,`A${row+1}:H${row+1}`,`원본 파일명: ${file} (예시)`);
 const bytes=await fs.readFile(`${dir}/${img}`);
 evidence.images.add({dataUrl:`data:image/png;base64,${bytes.toString('base64')}`,anchor:{from:{row:row+1,col:0},extent:{widthPx:740,heightPx:260}}});
}
merge(evidence,'A35:H36','LOGOUT-01은 건너뜀 상태이므로 증적이 없습니다. 보고용 촬영 전에 실패하면 실패한 동작에서 자동 촬영한 이미지를 같은 업무 단계에 연결합니다.');evidence.getRange('A35:H36').format.wrapText=true;

const guide=sheets['양식안내'];title(guide,'양식 수정과 데이터 연결','F','이 파일은 완성 결과의 예시입니다. 애플리케이션의 자동 생성 기능은 아직 연결하지 않았습니다.');
[22,26,32,42,23,38].forEach((w,i)=>guide.getRangeByIndexes(0,i,38,1).format.columnWidth=w);
header(guide,'A5:F5',['이름 범위','대상 시트','현재 위치','연결할 데이터','분류','수정 방법']);
guide.getRange('A6:F14').values=[
 ['REPORT_TITLE','보고서','A2:H2','report.title','정적 / 직접 입력','문서 제목 변경'],
 ['PROJECT_NAME','보고서','C4:H4','report.project','직접 입력','연한 노랑 셀 수정'],
 ['AUTHOR','보고서','C5:E5','report.author','직접 입력','연한 노랑 셀 수정'],
 ['REPORT_DATE','보고서','G5:H5','report.createdAt','직접 입력','날짜 값 수정'],
 ['CASE_ROW','케이스','A6:H6','uiTest.cases[]','반복 행 원형','이름 범위 유지 후 서식 변경'],
 ['STEP_ROW','업무단계','A6:K6','uiTest.reportSteps[]','반복 행 원형','이름 범위 유지 후 서식 변경'],
 ['ACTION_ROW','실행상세','A6:J6','uiTest.actions[]','반복 행 원형','기존 동작 번호 유지'],
 ['EVIDENCE_BLOCK','증적','A5:H17','uiTest.evidence[]','반복 이미지 블록','이미지와 제목 영역 수정'],
 ['REVIEW_NOTE','보고서','A22:H24','report.reviewNote','직접 입력','검토 의견 작성']
];guide.getRange('A6:F14').format.wrapText=true;guide.getRange('A6:F14').format.rowHeight=48;
const notes=[
 ['수정 범위','고정 문구·색상·글꼴·행 높이·인쇄 영역은 직접 수정할 수 있습니다.'],
 ['이름 범위','범위를 이동할 때는 이름도 함께 이동하세요. 이름을 삭제하거나 중복하지 마세요.'],
 ['반복 영역','CASE_ROW·STEP_ROW는 첫 행의 원형입니다. 현재 샘플 전체 데이터 영역과 구분합니다.'],
 ['집계 확장','케이스·업무 단계는 6~205행, 실행 상세는 6~505행을 집계합니다. 더 늘릴 때 수식을 확장하세요.'],
 ['판정 기준','촬영 성공만으로 업무 성공을 판정하지 않습니다. 검증 없는 단계는 미검증으로 기록합니다.'],
 ['실패 연결','실패한 실행 동작의 caseId·reportStepId로 자동 실패 이미지를 연결합니다.'],
 ['순서','표시 순서는 원본 시나리오의 등장 순서입니다. ID는 행 번호와 독립적으로 유지합니다.'],
 ['재생성','수정한 결과물은 별도 파일로 보관합니다. 새 생성 파일로 수작업 수정본을 덮어쓰지 않습니다.'],
 ['출처','대화에서 합의한 로그인·로그아웃 시나리오를 바탕으로 만든 가상 예시 데이터입니다.'],
 ['표준','OpenDocument Spreadsheet (ODS). https://docs.oasis-open.org/office/OpenDocument/v1.3/os/part3-schema/OpenDocument-v1.3-os-part3-schema.html']
];
notes.forEach(([a,b],i)=>{write(guide,`A${17+i*2}`,a);merge(guide,`B${17+i*2}:F${18+i*2}`,b);guide.getRange(`B${17+i*2}:F${18+i*2}`).format.wrapText=true;});
guide.freezePanes.freezeRows(5);
for(const [s,range] of [[steps,'G6:G205'],[cases,'D6:D205'],[actions,'F6:F505']]){
 for(const [state,color] of [['실패','#FBE7E4'],['건너뜀','#ECEDE9'],['미검증','#FFF0CA']])s.getRange(range).conditionalFormats.add('containsText',{text:state,format:{fill:color}});
}
wb.recalculate();
assert.equal(report.getRange('B12').values[0][0],2);
assert.equal(report.getRange('B13').values[0][0],3);
assert.equal(report.getRange('C15').values[0][0],11100);
assert.deepEqual(cases.getRange('D6:D7').values,[['실패'],['건너뜀']]);
// 원본의 업무 단계 판정을 바꾸었을 때 집계가 따라 바뀌는지 확인하고 복구합니다.
write(steps,'G7','성공');assert.equal(cases.getRange('D6').values[0][0],'성공');assert.equal(report.getRange('C13').values[0][0],2);write(steps,'G7','실패');wb.recalculate();
console.log((await wb.inspect({kind:'match',searchTerm:'#REF!|#DIV/0!|#VALUE!|#NAME\\?|#NUM!|#NULL!',options:{useRegex:true,maxResults:20},summary:'formula error scan'})).ndjson);
const out=await SpreadsheetFile.exportXlsx(wb);await out.save(`${dir}/authoring.xlsx`);
for(const [sheetName,range,file] of [['보고서','A1:H27','report'],['케이스','A1:H8','cases'],['업무단계','A1:K9','steps'],['증적','A1:H36','evidence'],['실행상세','A1:J17','actions'],['양식안내','A1:F36','guide']]){
 const blob=await wb.render({sheetName,range,scale:1.3,format:'png'});await fs.writeFile(`${dir}/${file}.png`,new Uint8Array(await blob.arrayBuffer()));
}
console.log('Created workbook and six sheet previews.');
