---
title: SQLite · 작업 CRUD 코드 생성
connection:
  type: sqlite
  # 대시보드 실행 폴더 기준입니다. DASHBOARD_DB_PATH를 바꿨다면 같은 경로로 수정하세요.
  path: data/dashboard.db
query:
  # 한 행이 한 컬럼의 정의입니다. 작업 데이터가 없어도 테이블 구조로 생성할 수 있습니다.
  sql: |
    SELECT name AS COLUMN_NAME,
           type AS DATA_TYPE,
           CASE WHEN "notnull" = 1 OR pk > 0 THEN 0 ELSE 1 END AS NULLABLE,
           pk AS PK_POSITION,
           CASE WHEN name = 'id' OR hidden IN (2, 3) THEN 1 ELSE 0 END AS IS_GENERATED,
           CASE name
             WHEN 'id' THEN '작업 번호 · SQLite가 생성하므로 INSERT에서 제외'
             WHEN 'title' THEN '작업 제목'
             WHEN 'status' THEN '작업 상태 · todo, doing, done'
             WHEN 'notes' THEN '작업 메모'
             WHEN 'updated_at' THEN '변경 일시 문자열'
             ELSE ''
           END AS COMMENT
    FROM pragma_table_xinfo(:table)
    ORDER BY cid
  parameters:
    table: work_items
  max_rows: 100
  timeout_seconds: 30
codegen:
  mode: metadata
  mapping:
    name: COLUMN_NAME
    type: DATA_TYPE
    nullable: NULLABLE
    pk_position: PK_POSITION
    generated: IS_GENERATED
    comment: COMMENT
workItem:
  table: work_items
  service: WorkItem
  serviceNm: 작업 관리
  package: com.example.work
---

# 실제 테이블로 작업 CRUD 생성하기

1. 대시보드를 실행합니다. 시작할 때 `work_items` 테이블이 자동으로 준비됩니다.
2. **DB 조회**에서 **SQLite · 작업 CRUD 코드 생성 예시**를 선택합니다.
3. `connection.path`를 확인하고 **SQL 실행**을 누릅니다. 기본 테이블에서는 컬럼 정의 5행이 표시됩니다.
4. **code_gen으로 보내기**를 누르고 생성 대상을 모두 선택해 **코드 미리보기**를 실행합니다.
5. 다음 5개 파일의 내용과 한글 주석을 확인한 후 ZIP을 다운로드합니다.

```text
src/main/java/com/example/work/WorkItemController.java
src/main/java/com/example/work/WorkItemService.java
src/main/java/com/example/work/WorkItemVO.java
src/main/java/com/example/work/WorkItemMapper.java
src/main/resources/mappers/WorkItemMapper.xml
```

## 생성 결과 읽기

- Controller: `/api/work-item`의 목록·단건 조회·입력·수정·삭제 요청을 받습니다.
- Service: Controller에서 받은 요청을 Mapper에 전달하는 업무 처리 확장 지점입니다.
- VO: `id`는 `Long`, 나머지 TEXT 컬럼은 `String` 속성으로 생성됩니다. `updated_at`은 `updatedAt`이 됩니다.
- Mapper Java: Service에서 호출할 메서드와 MyBatis 매개변수 이름을 선언합니다.
- Mapper XML: 컬럼과 VO 속성 연결 및 CRUD SQL을 정의합니다. `id`는 PK이며 INSERT·UPDATE 대상 컬럼에서 제외됩니다.

## 대상 프로젝트에 적용하기

생성 파일은 별도 Spring Boot + MyBatis 프로젝트에 넣어 사용합니다.
대상 프로젝트의 MyBatis 의존성과 DataSource를 준비하고 Mapper XML 경로를 `classpath:/mappers/*.xml`로 설정하세요.
이 대시보드 자체는 JdbcClient로 데이터를 저장하며 MyBatis는 생성 코드 검증용 테스트 의존성입니다.

이 예시는 PK를 이용한 CRUD 골격입니다. 제목·상태 검증, 존재하지 않는 ID 처리, 목록 페이징은 업무 규칙에 맞게 추가하세요.
INSERT는 `title`, `status`, `notes`, `updatedAt`을 모두 전달하므로 값과 변경 일시는 대상 Service에서 준비하세요.
자동 생성한 ID를 VO로 다시 받는 설정은 포함하지 않습니다.

코드 생성 중에는 SQL을 재실행하지 않습니다. 테이블이 바뀌었거나 앱을 재시작했다면 DB 조회부터 다시 진행하세요.
