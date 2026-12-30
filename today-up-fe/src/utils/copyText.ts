/** 글을 복사하고 성공했는지 돌려준다. */
export async function copyText(text: string) {
  // navigator.clipboard는 https나 localhost에서만 있다. 그 밖의 주소에서는 예전 방식으로 복사한다.
  if (navigator.clipboard) {
    try {
      await navigator.clipboard.writeText(text);
      return true;
    } catch {
      // 권한이 막혀 있으면 아래 방식으로 다시 해 본다.
    }
  }
  const textarea = document.createElement('textarea');
  textarea.value = text;
  textarea.readOnly = true;
  textarea.style.position = 'fixed';
  textarea.style.opacity = '0';
  document.body.append(textarea);
  textarea.select();
  const copied = document.execCommand('copy');
  textarea.remove();
  return copied;
}
