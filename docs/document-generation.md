# ODS 문서 생성

`/document-generation`에서 정적 문서, 가상 예시 결과, 완료된 UI 테스트 실행을 ODS로 생성합니다.
문서 생성·양식 관리·생성 이력의 세 탭을 제공합니다. 화면 미리보기는 생성 ODS와 같은 데이터 스냅샷을 사용하며 인쇄 배치를 재현하는 뷰어는 아닙니다.

## UI 테스트의 보고 단계

원문 예시는 [ui-test-report.md](../examples/ui-test-report.md)에 있습니다. 가상의 로그인 앱에 대한 예시이므로 실제 실행 전 대상 URL과 요소 조건을 수정하세요.

```yaml
cases:
  TC-001:
    title: 목록 조회
    precondition: 대상 앱을 사용할 수 있다.
step:
  - action: goto
    url: /work
    case: TC-001
  - action: assert_visible
    role: button
    name: 작업 추가
  - action: screenshot
    report:
      id: WORK-01
      title: 작업 보드 확인
      expected: 작업 추가 버튼이 표시된다.
```

위 항목은 MD의 `---` 프론트매터 안에 작성합니다. `case`는 다음 case 선언까지 유지합니다. 케이스는 연속된 하나의 블록이어야 하며 처음 등장한 순서로 문서에 표시합니다. 케이스·보고 단계 ID는 영문으로 시작하는 64자 이하의 영문·숫자·밑줄·하이픈입니다. 보고 단계 ID는 시나리오 전체에서 고유해야 합니다.

`report`는 screenshot에만 지정합니다. 이전 보고 단계 다음 동작부터 현재 screenshot까지 하나의 업무 단계입니다. 실행 전에 전체 구간을 계산하므로 촬영 전에 클릭이나 검증이 실패해도 해당 단계의 실패로 기록됩니다. 존재하는 `failure.png`를 같은 단계의 증적으로 연결합니다. 실패 이후 동작과 후속 케이스는 건너뜁니다.

`report.expected`는 설명이며 실제 검증은 `assert_visible`·`assert_text`가 수행합니다. 검증 없이 실행만 성공하면 미검증입니다. 부분 실행은 일부 미실행, 중지는 중지로 표시합니다. 보고 단계 뒤의 남은 동작은 후속 동작으로 묶으며 라벨이 전혀 없는 기존 MD는 전체 실행 한 단계로 문서화합니다. 기존 저장 결과에는 저장된 scenario.md에서 구간 정보를 보완합니다.

실행 결과 JSON의 각 동작에는 `case_id`, `case_title`, `report_step_id`, `report_step_title`, `report_order`, `expected`, `artifacts`를 저장합니다. 입력값과 비밀번호는 문서 데이터에 포함하지 않습니다. 실제 증적 이미지는 해당 실행이 촬영한 내용을 그대로 포함합니다.

## 양식 수정

기본 양식을 다운로드한 뒤 고정 문구·서식·행 높이·시트명·이름 범위의 위치를 수정할 수 있습니다. 수정 파일을 2MB 이하 ODS로 등록하면 기존 파일을 덮어쓰지 않는 새 버전이 됩니다.

| 이름 범위 | 데이터 / 규칙 |
| --- | --- |
| REPORT_TITLE | 문서 제목 |
| PROJECT_NAME | 프로젝트 |
| AUTHOR | 작성자 |
| REPORT_DATE | 서울 시간대의 생성일 |
| RUN_ID | 실행 ID 또는 해당 없음 |
| REVIEW_NOTE | 검토 의견 |
| SOURCE_NOTE | 출처·실행 상태·경고 |
| DURATION_TOTAL | 동작 소요 합계(ms), 실제 벽시계 실행 시간과 구분 |
| CASE_TOTAL / CASE_PASSED / CASE_FAILED / CASE_SKIPPED / CASE_OTHER | 케이스 전체·성공·실패·건너뜀·기타 집계 |
| STEP_TOTAL / STEP_PASSED / STEP_FAILED / STEP_SKIPPED / STEP_OTHER | 업무 단계 집계 |
| CASE_ROW | 8열 한 행: ID, 제목, 사전 조건, 결과, 단계 수, 검증 수, 시간, 검토 의견 |
| STEP_ROW | 11열 한 행: 케이스, 순서, 단계 ID, 제목, 기대 결과, 실제 결과, 상태, 시간, 동작 범위, 증적 ID, 검증 수 |
| ACTION_ROW | 10열 한 행: 번호, 케이스, 단계, action, 대상, 상태, 검증 판정, 시간, 증적 파일, 오류 |
| EVIDENCE_BLOCK | 이미지 블록의 시작 범위. 제목·파일명·이미지 순서로 반복 |

필수 이름은 삭제하거나 중복하지 마세요. 반복표의 열 순서와 열 개수는 유지하며 각 표와 증적은 별도 시트에 둡니다. 반복표 아래의 행은 생성 데이터로 교체되므로 고정 문구는 표 위나 별도 시트에 배치하세요. 요약 필드는 반복표 밖의 요약 시트에 둡니다. 이름 범위는 2000행·100열 안에 지정합니다. 증적은 가로세로 비율을 유지해 19cm × 6.7cm 안에 맞추며, 실제 ODS에서 필요에 맞게 이미지 크기를 수정할 수 있습니다. 증적 PNG는 파일당 4MB, 전체 40MB 이하를 지원합니다.

생성 시 요약·집계는 데이터의 계산값으로 입력합니다. 결과물을 수작업으로 수정해도 전체 집계가 자동 재계산되지는 않습니다. 새 실행 결과로 업데이트하려면 다시 생성하세요. 사용자가 추가한 고정 시트·양식 상단의 문구·스타일은 유지합니다. 원본 양식에 외부 리소스나 스크립트는 포함할 수 없습니다.

## 저장 및 확장 구조

`DASHBOARD_DOCUMENT_PATH` 기본값은 `data/generated_documents`입니다.

```text
templates/<양식 UUID>.ods
templates/<양식 UUID>.json
runs/<생성 UUID>/report.ods
runs/<생성 UUID>/snapshot.json
runs/<생성 UUID>/manifest.json
```

manifest에는 양식 버전·실행 ID·생성 시각을 남깁니다. 스냅샷과 ODS 내부 이미지로 미리보기를 제공하므로 원본 UI 테스트 폴더가 없어져도 이미 생성한 문서를 열 수 있습니다. 목록에는 최근 100개를 표시하며 파일은 자동 삭제하지 않습니다. 양식과 문서 디렉터리를 함께 백업하세요.

Java `documentgen` 패키지의 역할은 다음과 같습니다.

- `DocumentTemplates`: 기본·수정 양식의 읽기, 검증, 새 버전 등록
- `UiTestDocumentSource`: 실행 결과와 가상 예시를 `DocumentModel`로 변환
- `OdsRenderer`: 이름 범위 입력, 반복 행, PNG 삽입, ZIP 패키징
- `DocumentGenerationService`: 생성·스냅샷·파일·이력
- `DocumentGenerationController`: 화면 API

DB 조회 등 새 데이터 소스를 연결할 때는 ODS 작성 코드 대신 문서 모델을 만드는 소스를 추가하세요. 표의 항목·열 순서를 바꾸려면 문서 모델, 렌더러의 행 데이터, 화면 미리보기 컬럼을 함께 변경합니다. 현재는 임의의 YAML 수식·스크립트 실행을 제공하지 않습니다.
