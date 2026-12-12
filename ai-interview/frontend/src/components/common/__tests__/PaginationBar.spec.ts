import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import { describe, expect, it, vi } from 'vitest'

import PaginationBar from '@/components/common/PaginationBar.vue'

describe('PaginationBar', () => {
  it('展示总数并转发翻页事件', () => {
    const wrapper = mount(PaginationBar, {
      props: { page: 1, size: 10, total: 25 },
    })

    expect(wrapper.find('.el-pagination').exists()).toBe(true)
    expect(wrapper.get('.el-pagination__total').text()).toContain('25')

    const pagination = wrapper.findComponent({ name: 'ElPagination' })
    pagination.vm.$emit('current-change', 2)
    expect(wrapper.emitted('update:page')).toEqual([[2]])
  })

  it('切换每页条数时向上抛出 size', () => {
    const wrapper = mount(PaginationBar, {
      props: { page: 2, size: 10, total: 25 },
    })

    const pagination = wrapper.findComponent({ name: 'ElPagination' })
    pagination.vm.$emit('size-change', 20)
    expect(wrapper.emitted('update:size')).toEqual([[20]])
  })

  it('收窄视口会折叠长页码，保留当前页和跳到末页的能力', async () => {
    const events = new EventTarget()
    const media = Object.assign(events, {
      matches: false,
      media: '(max-width: 640px)',
      onchange: null,
      addListener: vi.fn(),
      removeListener: vi.fn(),
    })
    vi.spyOn(window, 'matchMedia').mockReturnValue(media)
    const remove = vi.spyOn(media, 'removeEventListener')
    const wrapper = mount(PaginationBar, {
      props: { page: 7, size: 10, total: 123 },
    })
    try {
      const pageButtons = () => wrapper.findAll('li')
      const wideCount = pageButtons().length
      media.matches = true
      media.dispatchEvent(new Event('change'))
      await nextTick()
      expect(pageButtons().length).toBeLessThan(wideCount)
      expect(wrapper.get('[aria-current="true"]').text()).toBe('7')
      expect(wrapper.emitted('update:page')).toBeUndefined()
      await pageButtons()
        .find((button) => button.text() === '13')!
        .trigger('click')
      expect(wrapper.emitted('update:page')).toEqual([[13]])
    } finally {
      wrapper.unmount()
    }
    expect(remove).toHaveBeenCalledWith('change', expect.any(Function))
  })

  it('禁用时传递 disabled 给分页组件', () => {
    const wrapper = mount(PaginationBar, {
      props: { page: 1, size: 10, total: 0, disabled: true },
    })
    const pagination = wrapper.findComponent({ name: 'ElPagination' })
    expect(pagination.props('disabled')).toBe(true)
  })
})
