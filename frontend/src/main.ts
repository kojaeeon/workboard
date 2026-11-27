/** 화면 시작점: Thymeleaf가 만든 HTML에 Vue 로직을 연결합니다. 페이지는 최초 한 번만 마운트하고 숨김 상태로 보관해 메뉴 이동 후에도 입력값을 유지합니다. */
import { createApp, h, reactive, type Component } from 'vue'
import { Quasar, Dialog, Notify } from 'quasar'
import * as QuasarComponents from 'quasar'
import ko from 'quasar/lang/ko-KR'
import { api, error } from './shared/api'
import 'quasar/dist/quasar.css'
import '@quasar/extras/material-icons/material-icons.css'
import './theme.css'

const pages = {
  documents: () => import('./features/documents/DocumentsPage'),
  work: () => import('./features/work/WorkPage'),
  schedule: () => import('./features/schedule/SchedulePage'),
  'ui-test': () => import('./features/automation/UiTestPage'),
  codegen: () => import('./features/codegen/CodeGenPage'),
  'document-generation': () => import('./features/documentgen/DocumentGenerationPage'),
  database: () => import('./features/database/DatabaseQueryPage'),
  mindmap: () => import('./features/mindmap/MindMapPage'),
}

type Page = keyof typeof pages
type Settings = { app_theme: string; mermaid_theme: string }

const pageHost = document.querySelector<HTMLElement>('#workspace-pages')!
const message = document.querySelector<HTMLElement>('#workspace-message')!
const links = [...document.querySelectorAll<HTMLAnchorElement>('.workspace-nav a[data-page]')]
const state = reactive({
  settings: { app_theme: 'light', mermaid_theme: 'default' },
  queryId: new URL(location.href).searchParams.get('queryId'),
  reportRunId: new URL(location.href).searchParams.get('runId'),
})
const controls = [
  document.querySelector<HTMLSelectElement>('select[name=app_theme]')!,
  document.querySelector<HTMLSelectElement>('select[name=mermaid_theme]')!,
]
const quasarOptions = {
  components: Object.fromEntries(
    Object.entries(QuasarComponents).filter(([name]) => /^Q[A-Z]/.test(name)),
  ),
  plugins: { Dialog, Notify },
  lang: ko,
  config: { brand: { primary: '#b89a60', secondary: '#7d897b', accent: '#cbb788' } },
}
const mounted = new Set<Page>()
let navigation = 0

function showMessage(text: string) {
  message.textContent = text
  message.hidden = !text
}

function applyTheme() {
  QuasarComponents.Dark.set(state.settings.app_theme === 'dark')
}

function pageLink(page: Page) {
  return links.find((link) => link.dataset.page === page)!
}

function codegen(id: string | null) {
  const url = new URL(pageLink('codegen').href)
  if (id) url.searchParams.set('queryId', id)
  return url
}

function clearQuery() {
  state.queryId = null
  if (location.pathname === codegen(null).pathname) {
    history.replaceState(null, '', codegen(null))
  }
}

function documentGeneration(id: string | null) {
  const url = new URL(pageLink('document-generation').href)
  if (id) url.searchParams.set('runId', id)
  return url
}

// 서버 HTML을 Vue 템플릿으로 사용합니다. 페이지별 props와 이벤트는 여기서 연결합니다.
function mount(page: Page, host: HTMLElement, widget: Component) {
  const panel = { ...widget, template: host.innerHTML }
  const app = createApp({
    render: () => {
      switch (page) {
        case 'documents':
          return h(panel, {
            dark: state.settings.app_theme === 'dark',
            theme: state.settings.mermaid_theme,
          })
        case 'ui-test':
          return h(panel, {
            dark: state.settings.app_theme === 'dark',
            onGenerateDocument: (id: string) =>
              void showPage('document-generation', documentGeneration(id), true),
          })
        case 'document-generation':
          return h(panel, { runId: state.reportRunId })
        // DB 조회 결과는 queryId만 전달하고 실제 컬럼 스냅샷은 코드 생성 화면이 서버에서 읽습니다.
        case 'database':
          return h(panel, {
            dark: state.settings.app_theme === 'dark',
            onGenerate: (id: string) => void showPage('codegen', codegen(id), true),
            onInvalidate: (id: string) => {
              if (id === state.queryId) clearQuery()
            },
          })
        case 'codegen':
          return h(panel, { queryId: state.queryId, onClearQuery: clearQuery })
        default:
          return h(panel)
      }
    },
  })
  app.use(Quasar, quasarOptions).mount(host)
  mounted.add(page)
}

// 이미 연 화면은 재사용합니다. 처음 여는 메뉴만 서버 HTML과 해당 화면 모듈을 가져옵니다.
async function showPage(page: Page, url: URL, push = false) {
  const request = ++navigation
  showMessage('')
  try {
    let host = pageHost.querySelector<HTMLElement>(`[data-workboard-page="${page}"]`)
    if (!host) {
      const response = await fetch(url)
      if (!response.ok) throw new Error(`화면 요청 실패 (${response.status})`)
      const view = new DOMParser().parseFromString(await response.text(), 'text/html')
      host = view.querySelector<HTMLElement>(`#workspace-pages > [data-workboard-page="${page}"]`)
      if (!host) throw new Error('화면을 찾을 수 없습니다.')
    }
    const widget = mounted.has(page) ? undefined : (await pages[page]()).default
    // 메뉴를 빠르게 바꿨을 때 이전 요청이 늦게 도착해 최신 화면을 덮어쓰는 것을 막습니다.
    if (request !== navigation) return

    if (page === 'codegen') state.queryId = url.searchParams.get('queryId')
    if (page === 'document-generation') state.reportRunId = url.searchParams.get('runId')
    if (host.parentElement !== pageHost) pageHost.append(host)
    for (const panel of pageHost.children) (panel as HTMLElement).hidden = panel !== host
    if (widget) mount(page, host, widget)
    links.forEach((link) => {
      if (link.dataset.page === page) link.setAttribute('aria-current', 'page')
      else link.removeAttribute('aria-current')
    })
    const label = pageLink(page).querySelector('[data-page-label]')?.textContent?.trim()
    document.title = label ? `${label} · KJA_BOARD` : 'KJA_BOARD'
    if (push && url.href !== location.href) history.pushState(null, '', url)
  } catch (failure) {
    if (request === navigation) {
      showMessage(failure instanceof Error ? failure.message : String(failure))
      if (!mounted.has(page)) {
        const host = pageHost.querySelector<HTMLElement>(`[data-workboard-page="${page}"]`)
        if (host) host.hidden = true
      }
    }
  }
}

function currentPage(): Page {
  return (links.find((link) => link.pathname === location.pathname)?.dataset.page ??
    'documents') as Page
}

async function start() {
  let settingsError = ''
  try {
    Object.assign(state.settings, await api<Settings>('/settings'))
  } catch (failure) {
    settingsError = failure instanceof Error ? failure.message : String(failure)
  }

  await showPage(currentPage(), new URL(location.href))
  if (settingsError && message.hidden) showMessage(settingsError)
  applyTheme()
  for (const control of controls) {
    const key = control.name as keyof Settings
    control.value = state.settings[key]
    control.disabled = false
    control.addEventListener('change', async () => {
      const value = control.value
      control.disabled = true
      try {
        await api(`/settings/${key}`, 'PUT', { value })
        state.settings[key] = value
        applyTheme()
      } catch (failure) {
        error(failure)
      } finally {
        control.value = state.settings[key]
        control.disabled = false
      }
    })
  }

  for (const link of links) {
    link.addEventListener('click', (event) => {
      if (event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey)
        return
      event.preventDefault()
      const page = link.dataset.page as Page
      const url =
        page === 'codegen'
          ? codegen(state.queryId)
          : page === 'document-generation'
            ? documentGeneration(state.reportRunId)
            : new URL(link.href)
      void showPage(page, url, true)
    })
  }
  addEventListener('popstate', () => void showPage(currentPage(), new URL(location.href)))
}

void start()
