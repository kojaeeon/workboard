/** 캘린더와 편집기의 로컬 JS/CSS를 동적으로 읽습니다. 같은 URL의 Promise를 공유해 중복 로드를 막고 실패하면 재시도할 수 있게 캐시에서 제거합니다. */
const loaded = new Map();
export function loadResource(url) {
  if (!loaded.has(url)) loaded.set(url, new Promise((resolve, reject) => {
    const css = url.endsWith('.css');
    const element = document.createElement(css ? 'link' : 'script');
    if (css) { element.rel = 'stylesheet'; element.href = url; } else { element.src = url; element.async = false; }
    element.onload = resolve; element.onerror = () => { loaded.delete(url); reject(new Error(`리소스를 불러오지 못했습니다: ${url}`)); };
    document.head.appendChild(element);
  }));
  return loaded.get(url);
}
