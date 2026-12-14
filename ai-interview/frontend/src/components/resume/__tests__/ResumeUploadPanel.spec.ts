import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import { describe, expect, it, vi } from 'vitest'

import ResumeUploadPanel from '@/components/resume/ResumeUploadPanel.vue'

function mountPanel(props: Record<string, unknown> = {}) {
  return mount(ResumeUploadPanel, {
    props,
    attachTo: document.body,
  })
}

function makeFile(name: string, size = 2048): File {
  const file = new File(['# 简历'], name, { type: 'text/markdown' })
  Object.defineProperty(file, 'size', { configurable: true, value: size })
  return file
}

async function chooseFile(wrapper: ReturnType<typeof mountPanel>, file: File): Promise<void> {
  const input = wrapper.get('[data-testid="resume-upload-input"]')
  Object.defineProperty(input.element, 'files', { configurable: true, value: [file] })
  await input.trigger('change')
}

describe('ResumeUploadPanel', () => {
  it('展示格式/大小/扫描件提示，未选文件时禁止提交', () => {
    const wrapper = mountPanel()
    expect(wrapper.text()).toContain('PDF')
    expect(wrapper.text()).toContain('10.0 MB')
    expect(wrapper.text()).toContain('.doc')
    expect(wrapper.get('[data-testid="resume-upload-submit"]').attributes('disabled')).toBeDefined()
    wrapper.unmount()
  })

  it('.doc、非白名单、空文件与超限文件就地提示且不选中', async () => {
    const wrapper = mountPanel()

    await chooseFile(wrapper, makeFile('resume.doc'))
    expect(wrapper.get('[data-testid="resume-file-error"]').text()).toContain('另存为 .docx')

    await chooseFile(wrapper, makeFile('resume.exe'))
    expect(wrapper.get('[data-testid="resume-file-error"]').text()).toContain('仅支持')

    await chooseFile(wrapper, makeFile('resume.md', 0))
    expect(wrapper.get('[data-testid="resume-file-error"]').text()).toContain('文件内容为空')

    await chooseFile(wrapper, makeFile('resume.md', 10 * 1024 * 1024 + 1))
    expect(wrapper.get('[data-testid="resume-file-error"]').text()).toContain('10MB')

    expect(wrapper.find('[data-testid="resume-selected-file"]').exists()).toBe(false)
    expect(wrapper.get('[data-testid="resume-upload-submit"]').attributes('disabled')).toBeDefined()
    wrapper.unmount()
  })

  it('合法文件显示 chip 并派发 submit（可选岗位随请求带上）', async () => {
    const wrapper = mountPanel()
    const file = makeFile('resume_demo.md')
    await chooseFile(wrapper, file)

    expect(wrapper.get('[data-testid="resume-selected-file"]').text()).toContain('resume_demo.md')
    expect(wrapper.get('[data-testid="resume-selected-file"]').text()).toContain('2.0 KB')
    expect(wrapper.find('[data-testid="resume-file-error"]').exists()).toBe(false)

    await wrapper.get('[data-testid="resume-upload-submit"]').trigger('click')
    expect(wrapper.emitted('submit')?.[0]).toEqual([file, undefined])

    const select = wrapper.findComponent({ name: 'ElSelect' })
    select.vm.$emit('update:modelValue', 3)
    await nextTick()
    await wrapper.get('[data-testid="resume-upload-submit"]').trigger('click')
    expect(wrapper.emitted('submit')?.[1]).toEqual([file, 3])
    wrapper.unmount()
  })

  it('支持拖拽文件，并可移除已选文件', async () => {
    const wrapper = mountPanel()
    const file = makeFile('drag.docx', 4096)

    await wrapper.get('.drop-zone').trigger('drop', { dataTransfer: { files: [file] } })
    expect(wrapper.get('[data-testid="resume-selected-file"]').text()).toContain('drag.docx')

    const remove = wrapper.findAll('button').find((button) => button.text() === '移除')
    expect(remove).toBeDefined()
    await remove?.trigger('click')
    expect(wrapper.find('[data-testid="resume-selected-file"]').exists()).toBe(false)
    expect(wrapper.get('[data-testid="resume-upload-submit"]').attributes('disabled')).toBeDefined()
    wrapper.unmount()
  })

  it('键盘可以打开选择框，上传期间键盘与拖放均不能替换文件', async () => {
    const wrapper = mountPanel()
    const zone = wrapper.get('[role="button"][aria-label="拖拽或点击选择简历文件"]')
    const picker = vi.spyOn(wrapper.get('input[type=file]').element as HTMLInputElement, 'click')
    await zone.trigger('keydown.enter')
    await zone.trigger('keydown.space')
    expect(picker).toHaveBeenCalledTimes(2)
    await chooseFile(wrapper, makeFile('original.md'))
    await wrapper.setProps({ submitting: true })
    expect(zone.attributes('aria-disabled')).toBe('true')
    expect(zone.attributes('tabindex')).toBe('-1')
    await zone.trigger('keydown.enter')
    await zone.trigger('drop', { dataTransfer: { files: [makeFile('second.md')] } })
    expect(picker).toHaveBeenCalledTimes(2)
    expect(wrapper.get('[data-testid="resume-selected-file"]').text()).toContain('original.md')
    picker.mockRestore()
    wrapper.unmount()
  })

  it('上传中锁定提交并展示进度', () => {
    const wrapper = mountPanel({ submitting: true, progress: 42, positions: [] })
    const submit = wrapper.get('[data-testid="resume-upload-submit"]')
    expect(submit.text()).toContain('42%')
    expect(submit.attributes('disabled')).toBeDefined()
    expect(wrapper.text()).toContain('正在上传并校验文件')
    wrapper.unmount()
  })

  it('配额 10010 就地提示，并提供去清理旧简历入口', async () => {
    const wrapper = mountPanel({
      errorText: '简历数量/频次超出限额',
      errorCode: 10010,
      traceId: 'trace-quota',
      quotaExceeded: true,
    })
    const alert = wrapper.get('[data-testid="resume-quota-error"]')
    expect(alert.text()).toContain('简历数量/频次超出限额')
    expect(alert.text()).toContain('10010')
    expect(alert.text()).toContain('trace-quota')

    await wrapper.get('[data-testid="resume-quota-action"]').trigger('click')
    expect(wrapper.emitted('quota-action')).toHaveLength(1)
    wrapper.unmount()
  })

  it('reset 清空已选文件，focus 不抛错', async () => {
    const wrapper = mountPanel()
    await chooseFile(wrapper, makeFile('resume.md'))
    expect(wrapper.find('[data-testid="resume-selected-file"]').exists()).toBe(true)

    ;(wrapper.vm as unknown as { reset: () => void }).reset()
    await nextTick()
    expect(wrapper.find('[data-testid="resume-selected-file"]').exists()).toBe(false)
    expect(() => (wrapper.vm as unknown as { focus: () => void }).focus()).not.toThrow()
    wrapper.unmount()
  })
})
