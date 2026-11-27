---
title: 작업 코드 생성 · 샘플 모드
workItem:
  # DB 테이블명입니다. 스키마가 있으면 APP.WORK_ITEMS처럼 작성합니다.
  table: work_items
  # 생성할 Java 클래스의 접두사입니다. WorkItemController처럼 사용합니다.
  service: WorkItem
  # 화면과 생성 파일에 표시할 업무 설명입니다.
  serviceNm: 작업 관리
  # Java 소스의 package 선언과 출력 폴더에 사용합니다.
  package: com.example.work
---

# MD 자동 입력으로 코드 생성 시작하기

1. **코드 생성** 메뉴에서 **기본 예시 · 작업 코드 생성**을 선택합니다.
2. 테이블명 `work_items`, 서비스명 `WorkItem`, 한글명 `작업 관리`, 패키지 `com.example.work`가 입력되는지 확인합니다.
3. Controller·Service·VO·Mapper를 모두 선택하고 **코드 미리보기**를 누릅니다.
4. 생성 파일을 선택해 내용을 확인하고 복사하거나 **전체 다운로드**로 `WorkItem.zip`을 받습니다.

샘플 모드는 DB에 연결하지 않으며 클래스 뼈대 3개와 Mapper XML 1개를 생성합니다.
실제 컬럼과 CRUD가 필요하면 **DB 조회**의 **SQLite · 작업 CRUD 코드 생성 예시**를 사용하세요.

## 생성 파일

```text
src/main/java/com/example/work/WorkItemController.java
src/main/java/com/example/work/WorkItemService.java
src/main/java/com/example/work/WorkItemVO.java
src/main/resources/mappers/WorkItemMapper.xml
```

예를 들어 첫 번째 파일은 다음처럼 생성됩니다.

```java
package com.example.work;

// 샘플: 작업 관리
// 대상 테이블: work_items
public class WorkItemController {
    // 실제 생성 서비스 연결 영역
}
```

입력을 바꾸면 기존 미리보기와 다운로드 ID는 초기화됩니다. 다시 미리보기를 실행하세요.
이 MD를 수정해 재사용하려면 **MD 보기**에 저장하거나 해당 파일이 있는 로컬 폴더를 등록하면 됩니다.
