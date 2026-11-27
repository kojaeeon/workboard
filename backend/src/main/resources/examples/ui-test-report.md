---
title: 로그인·로그아웃 보고서 예시
cases:
  TC-001:
    title: 정상 로그인
    precondition: 사용 가능한 테스트 계정이 존재한다.
  TC-002:
    title: 로그아웃
    precondition: 정상 로그인 상태이다.
browser:
  base_url: http://127.0.0.1:8080
  timeout: 10000
step:
  - action: goto
    url: /login
    case: TC-001
  - action: assert_visible
    label: 사용자명
  - action: screenshot
    report:
      id: LOGIN-01
      title: 로그인 화면 확인
      expected: 사용자명 입력란이 표시된다.
  - action: fill
    label: 사용자명
    value: test-user
  - action: fill
    label: 비밀번호
    value: example-password
  - action: click
    role: button
    name: 로그인
  - action: assert_visible
    text: 로그인 완료
  - action: screenshot
    report:
      id: LOGIN-02
      title: 정상 로그인 확인
      expected: 로그인 완료 문구가 표시된다.
  - action: click
    role: button
    name: 로그아웃
    case: TC-002
  - action: assert_visible
    label: 사용자명
  - action: screenshot
    report:
      id: LOGOUT-01
      title: 로그아웃 확인
      expected: 로그인 화면으로 돌아온다.
---

# 보고서 라벨 작성 예시

가상의 로그인 앱을 대상으로 한 문법 예시입니다. 실제 실행 전 시작 URL과 요소 조건을 대상 앱에 맞게 수정하세요.
대시보드 자체에는 /login 화면이 없습니다. 문서 생성 메뉴의 예시 결과는 이 시나리오를 실행하지 않고 만든 가상 결과입니다.

`case`는 다음 케이스 선언 전까지 유지됩니다. 같은 케이스를 떨어진 블록에서 다시 열 수 없습니다.
`report`는 screenshot에만 지정하며 이전 보고 단계 다음 동작부터 현재 촬영까지 하나의 업무 단계로 묶습니다.
기존 `label`, `id`, `attr`는 계속 화면 요소 검색에 사용합니다.

`report.expected`는 기대 결과의 설명입니다. 성공 판정은 assert_visible, assert_text 등의 실제 검증으로 수행합니다.
검증 없이 실행만 성공한 업무 단계는 미검증으로 표시합니다.
보고용 촬영 전에 실패해도 예정된 업무 단계는 실패로 남고 자동 실패 이미지가 연결됩니다.
첫 실패 이후의 단계와 후속 케이스는 건너뜁니다. 보고 단계 뒤의 남은 동작은 후속 동작 단계로 표시합니다.
보고 라벨이 없는 기존 시나리오는 전체 실행을 하나의 업무 단계로 묶어 문서화합니다.
