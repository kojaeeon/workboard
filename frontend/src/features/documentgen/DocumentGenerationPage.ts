/** 문서 생성 화면입니다. 생성 응답의 스냅샷으로 미리보기와 다운로드를 연결하고 양식은 새 버전으로 등록합니다. */
import { computed, defineComponent, onMounted, reactive, ref, watch } from 'vue'
import { api, act, error, success } from '../../shared/api'
import './DocumentGenerationPage.css'

interface Template {
  id: string
  title: string
  version: string
  builtIn: boolean
}
interface Run {
  id: string
  title: string
  status: string
  running: boolean
}
interface Generation {
  id: string
  title: string
  createdAt: string
  status: string
  fileName: string
  templateVersion: string
}
interface Evidence {
  id: string
  caseId: string
  stepId: string
  file: string
  caption: string
}
interface Model {
  title: string
  project: string
  author: string
  date: string
  source: string
  status: string
  reviewNote: string
  warnings: string[]
  cases: Record<string, unknown>[]
  steps: Record<string, unknown>[]
  actions: Record<string, unknown>[]
  evidence: Evidence[]
}
interface Result {
  generation: Generation
  document: Model
}
const layouts: Record<string, { key: string; label: string }[]> = {
  cases: [
    { key: 'id', label: '케이스 ID' },
    { key: 'title', label: '제목' },
    { key: 'precondition', label: '사전 조건' },
    { key: 'status', label: '결과' },
    { key: 'stepCount', label: '단계 수' },
    { key: 'durationMs', label: '시간(ms)' },
  ],
  steps: [
    { key: 'caseId', label: '케이스' },
    { key: 'order', label: '순서' },
    { key: 'id', label: '단계 ID' },
    { key: 'title', label: '제목' },
    { key: 'expected', label: '기대 결과' },
    { key: 'actual', label: '실제 검증 결과' },
    { key: 'status', label: '결과' },
    { key: 'evidenceIds', label: '증적' },
  ],
  actions: [
    { key: 'number', label: '#' },
    { key: 'stepId', label: '보고 단계' },
    { key: 'action', label: '동작' },
    { key: 'target', label: '대상' },
    { key: 'status', label: '결과' },
    { key: 'durationMs', label: '시간(ms)' },
    { key: 'error', label: '오류' },
  ],
}
export default defineComponent({
  props: { runId: { type: String, required: false } },
  setup(props) {
    const templates = ref<Template[]>([]),
      runs = ref<Run[]>([]),
      history = ref<Generation[]>([])
    const busy = ref(false),
      loading = ref(false),
      result = ref<Result>(),
      tab = ref('summary'),
      area = ref('generate')
    const uploadTitle = ref(''),
      uploadFile = ref<File>(),
      uploading = ref(false)
    const form = reactive({
      templateId: 'builtin',
      mode: 'sample',
      runId: '',
      title: 'UI 테스트 결과 보고서',
      project: '대시보드',
      author: '',
      reviewNote: '',
      includeEvidence: true,
    })
    let version = 0,
      openVersion = 0
    watch(
      form,
      () => {
        version++
        openVersion++
        result.value = undefined
      },
      { deep: true, flush: 'sync' },
    )
    const ready = computed(
      () => !!form.title.trim() && (form.mode !== 'ui-test' || !!form.runId) && !busy.value,
    )
    const model = computed(() => result.value?.document)
    const columns = computed(() =>
      (layouts[tab.value] || []).map((column) => ({
        name: column.key,
        label: column.label,
        field: column.key,
        align: 'left' as const,
        format: (v: unknown) => (Array.isArray(v) ? v.join(', ') : v == null ? '' : String(v)),
      })),
    )
    const records = computed(() =>
      model.value && ['cases', 'steps', 'actions'].includes(tab.value)
        ? model.value[tab.value as 'cases' | 'steps' | 'actions']
        : [],
    )
    const template = computed(() => templates.value.find((t) => t.id === form.templateId))
    async function refresh() {
      loading.value = true
      try {
        const [t, r, h] = await Promise.all([
          api<Template[]>('/document-generation/templates'),
          api<Run[]>('/ui-tests/runs'),
          api<Generation[]>('/document-generation/generations'),
        ])
        templates.value = t
        runs.value = r.filter((run) => !run.running)
        history.value = h
      } finally {
        loading.value = false
      }
    }
    async function generate() {
      if (!ready.value) return
      busy.value = true
      result.value = undefined
      const current = version
      try {
        const created = await api<Result>('/document-generation/generations', 'POST', { ...form })
        if (current === version) {
          result.value = created
          tab.value = 'summary'
        }
        history.value = await api<Generation[]>('/document-generation/generations')
        success('ODS 문서를 생성했습니다.')
      } catch (e) {
        error(e)
      } finally {
        busy.value = false
      }
    }
    async function open(id: string) {
      const current = ++openVersion
      await act(async () => {
        const saved = await api<Result>('/document-generation/generations/' + id)
        if (current !== openVersion) return
        result.value = saved
        tab.value = 'summary'
        area.value = 'generate'
      })
    }
    function chooseFile(event: Event) {
      const input = event.target as HTMLInputElement
      uploadFile.value = input.files?.[0]
      input.value = ''
    }
    async function upload() {
      if (!uploadFile.value || !uploadTitle.value.trim()) return
      uploading.value = true
      try {
        if (uploadFile.value.size > 2 * 1024 * 1024)
          throw new Error('ODS 양식은 2MB 이하로 등록하세요.')
        const data = new FormData()
        data.append('title', uploadTitle.value.trim())
        data.append('file', uploadFile.value)
        const saved = await api<Template>('/document-generation/templates', 'POST', data)
        await refresh()
        form.templateId = saved.id
        uploadFile.value = undefined
        uploadTitle.value = ''
        success('수정 양식을 새 버전으로 등록했습니다.')
      } catch (e) {
        error(e)
      } finally {
        uploading.value = false
      }
    }
    watch(
      () => props.runId,
      (id) => {
        if (id) {
          form.mode = 'ui-test'
          form.runId = id
          area.value = 'generate'
          void act(refresh)
        }
      },
      { immediate: true },
    )
    onMounted(() => void act(refresh))
    return {
      templates,
      runs,
      history,
      busy,
      loading,
      result,
      tab,
      area,
      form,
      model,
      columns,
      records,
      template,
      ready,
      refresh: () => act(refresh),
      generate,
      open,
      uploadTitle,
      uploadFile,
      uploading,
      chooseFile,
      upload,
      format: (v: unknown) => (Array.isArray(v) ? v.join(', ') : v == null ? '' : String(v)),
      dateTime: (value: string) =>
        new Date(value).toLocaleString('ko-KR', { timeZone: 'Asia/Seoul' }),
    }
  },
})
