# UI_TEST · jsfill 입력

`fill`·`text`가 편집 가능 여부 때문에 입력하지 못하는 input 또는 textarea에
`jsfill`을 명시적으로 사용합니다. DOM의 기본 value setter로 값을 설정한 뒤
버블링하는 `input`, `change` 이벤트를 순서대로 발생시킵니다.
readonly·disabled 속성 자체는 변경하지 않습니다.

```yaml
---
browser:
  base_url: http://127.0.0.1:8080
  timeout: 10000
step:
  - action: jsfill
    id: customerNo
    value: '00123456'
  - action: jsfill
    selector: '#memo'
    value: '조회 테스트'
    timeout: 15000
  - action: click
    role: button
    name: 조회
---
```

- `id`, `selector`, `role`, `label`, `attr`, `syscode`, `nth` 등 기존 요소 검색 규칙을 사용합니다. 보이는 대상 하나를 지정하세요.
- 대상과 `value`는 필수입니다. 빈 문자열 `value: ''`는 입력란을 비우며, 앞자리 0을 유지하려면 작은따옴표로 감싸세요.
- `timeout`은 밀리초이며 기존과 같이 100~120000 범위입니다.
- `frame` 이후에는 선택한 iframe 안에서 실행하고 `main_frame`으로 돌아옵니다.
- input·textarea 이외의 요소에는 실패합니다. contenteditable·커스텀 컴포넌트 전체를 대상으로 지정할 수 없습니다.
- 이벤트 처리 직후 값이 달라지면 실패하고 이후 단계를 중단합니다. 앱이 나중에 비동기로 값을 바꾸는 경우까지 성공을 보장하지는 않습니다.
- DOM 이벤트는 실제 키보드 입력과 다릅니다. 프레임워크 데이터셋·업무 값 반영 여부는 조회 결과 등으로 별도 확인하세요. 일반적인 입력에는 `fill`을 우선 사용합니다.

## 실제 브라우저 회귀 테스트

Chromium/Chrome 실행 파일이 준비된 개발 환경에서 다음 테스트를 실행할 수 있습니다.

```powershell
cd backend
./mvnw.cmd "-Dtest=AutomationAndCodeGenTest,JsFillBrowserTest" "-Dplaywright.chromium.executable=C:\Program Files\Google\Chrome\Application\chrome.exe" test
```

브라우저 테스트는 실행 파일 속성을 지정했을 때 수행합니다. readonly 입력, 앞자리 0·한글·따옴표,
여러 줄 textarea, input/change 이벤트, iframe, 지원하지 않는 요소와 값 원복 실패를 확인합니다.
