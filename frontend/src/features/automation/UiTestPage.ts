/** UI 테스트 화면 로직입니다. MD 단계 검사 후 실행을 요청하고 보고서를 주기적으로 조회해 단계 상태와 증적 다운로드를 갱신합니다. */
import { defineComponent } from 'vue'
import { computed, onMounted, onBeforeUnmount, ref } from 'vue'
import { api, act, error } from '../../shared/api'
import MarkdownEditor from '../documents/MarkdownEditor.vue'
import CodeBlock from '../../shared/CodeBlock.vue'
import './UiTestPage.css'
interface Source {
  key: string
  label: string
  location: string
}
interface Step {
  action: string
  label: string
  name: string
  selector: string
  id: string
  text: string
  url: string
}
interface Browser {
  browser: string
  executable_path: string | null
  viewport: { width: number; height: number }
  base_url: string
  timeout: number
  headless: boolean
}
interface Validation {
  title: string
  steps: Step[]
  browser: Browser
  reportSteps: {
    caseId: string
    caseTitle: string
    id: string
    title: string
    expected: string
    order: number
    from: number
    to: number
  }[]
}
interface Result {
  number: number
  action: string
  target: string
  status: string
  duration_ms: number | string
  strategy: string
  error: string
  case_id?: string
  case_title?: string
  report_step_id?: string
  report_step_title?: string
  expected?: string
  artifacts?: string[]
}
interface Report {
  id: string
  title: string
  status: string
  error: string
  steps: Result[]
  running: boolean
  files: string[]
  output: string
}

export default defineComponent({
  components: { MarkdownEditor, CodeBlock },
  props: {
    dark: { type: Boolean, required: true },
  },
  emits: ['generate-document'],
  setup(_props, { emit }) {
    const reportView = ref(false)
    const sources = ref<Source[]>([]),
      selected = ref('example:ui-test-smoke.md'),
      browserSelected = ref<string | null>(null),
      source = ref(''),
      browserMarkdown = ref(''),
      browserMessage = ref('시나리오의 browser 설정을 사용합니다.'),
      browserError = ref(false),
      browserPreview = ref<Browser>(),
      title = ref(''),
      baseUrl = ref('http://127.0.0.1:8080'),
      headed = ref(true),
      message = ref('시나리오를 확인하고 실행하세요.'),
      rows = ref<Result[]>([]),
      running = ref(false),
      stopping = ref(false),
      starting = ref(false),
      report = ref<Report>(),
      files = ref<string[]>([]),
      output = ref(''),
      refreshing = ref(false)
    const clientId = crypto.randomUUID()
    const disabled = computed(() => running.value || starting.value)
    const labels: Record<string, string> = {
      pending: '대기',
      starting: '준비',
      running: '실행 중',
      passed: '성공',
      failed: '실패',
      skipped: '건너뜀',
      cancelled: '중지',
    }
    const columns = [
      { name: 'number', label: '#', field: 'number', align: 'left' as const },
      { name: 'action', label: '동작', field: 'action', align: 'left' as const },
      { name: 'case_id', label: '케이스', field: 'case_id', align: 'left' as const },
      {
        name: 'report_step_title',
        label: '보고 단계',
        field: 'report_step_title',
        align: 'left' as const,
      },
      { name: 'target', label: '대상', field: 'target', align: 'left' as const },
      {
        name: 'status',
        label: '결과',
        field: (row: Result) => labels[row.status] || row.status,
        align: 'left' as const,
      },
      { name: 'duration_ms', label: 'ms', field: 'duration_ms', align: 'left' as const },
      { name: 'strategy', label: '요소 찾기', field: 'strategy', align: 'left' as const },
      { name: 'error', label: '오류', field: 'error', align: 'left' as const },
    ]
    // 보고용 촬영이 아직 실행되지 않아도 파서가 확정한 구간으로 결과를 묶습니다.
    const reportRows = computed(() => {
      const groups = new Map<string, Result[]>()
      for (const row of rows.value) {
        const key = row.report_step_id || 'LEGACY-01'
        if (!groups.has(key)) groups.set(key, [])
        groups.get(key)!.push(row)
      }
      return [...groups.entries()].map(([id, group]) => ({
        id,
        caseId: group[0]!.case_id || '',
        title: group[0]!.report_step_title || '전체 실행',
        expected: group[0]!.expected || '',
        range: `${group[0]!.number}~${group[group.length - 1]!.number}`,
        status: group.some((s) => s.status === 'failed')
          ? '실패'
          : group.some((s) => s.status === 'cancelled')
            ? '중지'
            : group.some((s) => ['pending', 'running'].includes(s.status))
              ? '대기 / 실행 중'
              : group.every((s) => s.status === 'skipped')
                ? '건너뜀'
                : group.some((s) => s.status !== 'passed')
                  ? '일부 미실행'
                  : group.some((s) => s.action.startsWith('assert_'))
                    ? '성공'
                    : '미검증',
        error: group.find((s) => s.error)?.error || '',
      }))
    })
    const reportColumns = [
      { name: 'caseId', label: '케이스', field: 'caseId', align: 'left' as const },
      { name: 'id', label: '단계 ID', field: 'id', align: 'left' as const },
      { name: 'title', label: '업무 단계', field: 'title', align: 'left' as const },
      { name: 'expected', label: '기대 결과', field: 'expected', align: 'left' as const },
      { name: 'range', label: '동작 범위', field: 'range', align: 'left' as const },
      { name: 'status', label: '결과', field: 'status', align: 'left' as const },
      { name: 'error', label: '오류', field: 'error', align: 'left' as const },
    ]
    const scenarioSources = computed(() =>
      sources.value.filter((s) => s.key !== 'example:browser.md'),
    )
    const image = computed(() =>
      files.value.includes('failure.png')
        ? 'failure.png'
        : files.value.includes('final.png')
          ? 'final.png'
          : '',
    )
    let timer: ReturnType<typeof setTimeout> | undefined,
      disposed = false,
      sourceVersion = 0,
      browserVersion = 0
    async function refresh() {
      refreshing.value = true
      try {
        await act(async () => {
          const result = await api<{ sources: Source[]; warnings: string[] }>('/ui-tests/sources')
          sources.value = result.sources
          result.warnings.forEach((w) => error(new Error(w)))
        })
      } finally {
        refreshing.value = false
      }
    }
    async function validate(sync = false) {
      try {
        const result = await api<Validation>('/ui-tests/validate', 'POST', {
          markdown: source.value,
          browserMarkdown: browserError.value ? undefined : browserMarkdown.value,
        })
        title.value = result.title
        rows.value = result.steps.map((step, i) => {
          const segment = result.reportSteps.find((s) => s.from <= i + 1 && s.to >= i + 1)
          return {
            number: i + 1,
            action: step.action,
            target: step.label || step.name || step.selector || step.id || step.text || step.url,
            status: 'pending',
            duration_ms: '',
            strategy: '',
            error: '',
            case_id: segment?.caseId,
            case_title: segment?.caseTitle,
            report_step_id: segment?.id,
            report_step_title: segment?.title,
            expected: segment?.expected,
          }
        })
        message.value = `${result.steps.length}단계 · 프론트매터 검증 완료`
        if (sync) {
          browserPreview.value = result.browser
          baseUrl.value = result.browser.base_url
          headed.value = !result.browser.headless
        }
        return result
      } catch (e) {
        rows.value = []
        message.value = e instanceof Error ? e.message : String(e)
        return null
      }
    }
    async function load(key: string) {
      selected.value = key
      const version = ++sourceVersion
      await act(async () => {
        const result = await api<{ content: string }>(
          '/ui-tests/source?key=' + encodeURIComponent(key),
        )
        if (version !== sourceVersion) return
        source.value = result.content
        await validate(true)
      })
    }
    async function applyBrowser(content: string) {
      try {
        const result = await api<Browser>('/ui-tests/browser', 'POST', {
          markdown: source.value,
          browserMarkdown: content,
        })
        browserMarkdown.value = content
        browserError.value = false
        browserPreview.value = result
        baseUrl.value = result.base_url
        headed.value = !result.headless
        browserMessage.value = content
          ? '브라우저 MD 적용 완료 · 실행 시 이 설정을 사용합니다.'
          : '시나리오의 browser 설정을 사용합니다.'
      } catch (e) {
        browserError.value = true
        browserMessage.value = '브라우저 MD 오류: ' + (e instanceof Error ? e.message : String(e))
        error(e)
      }
    }
    async function loadBrowser(key: string | null) {
      browserSelected.value = key
      const version = ++browserVersion
      if (!key) {
        browserMarkdown.value = ''
        browserError.value = false
        browserMessage.value = '시나리오의 browser 설정을 사용합니다.'
        await validate(true)
        return
      }
      try {
        const result = await api<{ content: string }>(
          '/ui-tests/source?key=' + encodeURIComponent(key),
        )
        if (version === browserVersion) await applyBrowser(result.content)
      } catch (e) {
        browserError.value = true
        browserMessage.value = '브라우저 MD 오류: ' + (e instanceof Error ? e.message : String(e))
        error(e)
      }
    }
    async function upload(event: Event, browser = false) {
      const input = event.target as HTMLInputElement,
        file = input.files?.[0]
      if (!file || disabled.value) return
      try {
        if (file.size > 2097152) throw new Error('2MB 이하 파일만 지원합니다.')
        const text = new TextDecoder('utf-8', { fatal: true }).decode(await file.arrayBuffer())
        if (browser) {
          browserSelected.value = null
          await applyBrowser(text)
        } else {
          selected.value = ''
          source.value = text
          await validate(true)
        }
      } catch (e) {
        if (browser) {
          browserError.value = true
          browserMessage.value = '브라우저 MD 오류: ' + String(e)
        }
        error(e)
      } finally {
        input.value = ''
      }
    }
    function applyReport(value: Report) {
      report.value = value
      running.value = value.running
      rows.value = value.steps
      output.value = value.output
      const passed = value.steps.filter((s) => s.status === 'passed').length
      message.value =
        stopping.value && value.running
          ? '중지 요청 중 · 브라우저를 정리하고 있습니다.'
          : `${labels[value.status] || value.status} · ${passed}/${value.steps.length} 성공${value.error ? '\n' + value.error : ''}`
      files.value = value.running ? [] : value.files
      if (!value.running) stopping.value = false
    }
    // 별도 JVM의 보고서를 주기적으로 조회합니다. 완료·실패·중지 상태에 따라 화면과 폴링을 갱신합니다.
    async function poll() {
      if (disposed || !report.value) return
      try {
        applyReport(await api<Report>(`/ui-tests/runs/${report.value.id}`))
      } catch (e) {
        message.value = '실행 상태를 확인하지 못했습니다. 연결 후 다시 확인합니다.'
      } finally {
        if (!disposed && running.value) timer = setTimeout(poll, 500)
      }
    }
    // 현재 입력값으로 실행 복사본을 만들고 실행 ID를 받아 보고서 조회를 시작합니다.
    async function start() {
      if (disabled.value || browserError.value) return
      starting.value = true
      try {
        if (!(await validate())) return
        files.value = []
        report.value = undefined
        stopping.value = false
        await act(async () => {
          const value = await api<Report>('/ui-tests/runs', 'POST', {
            markdown: source.value,
            browserMarkdown: browserMarkdown.value,
            baseUrl: baseUrl.value,
            headed: headed.value,
            clientId,
          })
          applyReport(value)
          if (value.running) timer = setTimeout(poll, 500)
        })
      } finally {
        starting.value = false
      }
    }
    async function stop() {
      if (!report.value) return
      stopping.value = true
      message.value = '중지 요청 중 · 브라우저를 정리하고 있습니다.'
      try {
        await api(`/ui-tests/runs/${report.value!.id}/stop`, 'POST')
      } catch (e) {
        stopping.value = false
        error(e)
      }
    }
    function artifact(name: string, preview = false) {
      return `/api/ui-tests/runs/${report.value?.id}/files/${encodeURIComponent(name)}${preview ? '?preview=true' : ''}`
    }
    onMounted(async () => {
      await refresh()
      await load(selected.value)
    })
    // 컴포넌트가 제거되면 타이머를 정리해 더 이상 화면에 없는 실행을 반복 조회하지 않도록 합니다.
    onBeforeUnmount(() => {
      disposed = true
      if (timer) clearTimeout(timer)
    })

    return {
      sources,
      selected,
      browserSelected,
      source,
      browserMessage,
      browserError,
      browserPreview,
      title,
      baseUrl,
      headed,
      message,
      rows,
      running,
      stopping,
      starting,
      files,
      output,
      refreshing,
      disabled,
      columns,
      scenarioSources,
      image,
      refresh,
      validate,
      load,
      loadBrowser,
      upload,
      start,
      stop,
      artifact,
      reportView,
      reportRows,
      reportColumns,
      generateDocument: () => {
        if (report.value && !running.value) emit('generate-document', report.value.id)
      },
      canGenerateDocument: computed(() => !!report.value && !running.value && !starting.value),
    }
  },
})
