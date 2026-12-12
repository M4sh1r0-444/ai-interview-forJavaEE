<script setup lang="ts">
import { onBeforeUnmount, ref } from 'vue'

const narrow = window.matchMedia('(max-width: 640px)')
const compact = ref(narrow.matches)
function syncWidth() {
  compact.value = narrow.matches
}
narrow.addEventListener('change', syncWidth)
onBeforeUnmount(() => narrow.removeEventListener('change', syncWidth))

withDefaults(
  defineProps<{
    page: number
    size: number
    total: number
    pageSizes?: number[]
    disabled?: boolean
  }>(),
  {
    pageSizes: () => [10, 20, 50],
    disabled: false,
  },
)

const emit = defineEmits<{
  'update:page': [page: number]
  'update:size': [size: number]
}>()

function handleCurrentChange(page: number): void {
  emit('update:page', page)
}

function handleSizeChange(size: number): void {
  emit('update:size', size)
}
</script>

<template>
  <nav class="pagination-bar" aria-label="分页" data-testid="pagination">
    <el-pagination
      background
      layout="total, sizes, prev, pager, next, jumper"
      :current-page="page"
      :pager-count="compact ? 5 : 7"
      :page-size="size"
      :page-sizes="pageSizes"
      :total="total"
      :disabled="disabled"
      @current-change="handleCurrentChange"
      @size-change="handleSizeChange"
    />
  </nav>
</template>

<style scoped>
.pagination-bar {
  display: flex;
  justify-content: flex-end;
  min-width: 0;
  padding: var(--space-3) var(--space-5) var(--space-2);
  overflow-x: auto;
}

.pagination-bar :deep(.el-pagination) {
  max-width: 100%;
  flex-wrap: wrap;
  row-gap: var(--space-2);
}

@media (max-width: 640px) {
  .pagination-bar {
    justify-content: flex-start;
    padding-inline: var(--space-2);
  }

  .pagination-bar :deep(.el-pagination__jump),
  .pagination-bar :deep(.el-pagination__sizes) {
    display: none;
  }

  .pagination-bar :deep(.el-pagination) {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr) auto;
    --el-pagination-item-gap: 0px;
    --el-pagination-button-width: 28px;
    --el-pagination-font-size: var(--font-size-sm);
  }

  .pagination-bar :deep(.el-pagination__total) {
    grid-column: 1 / -1;
  }

  .pagination-bar :deep(.el-pager) {
    justify-content: center;
    flex-wrap: wrap;
    row-gap: var(--space-2);
  }

  .pagination-bar :deep(.el-pagination.is-background :is(.btn-prev, .btn-next, .el-pager li)) {
    margin-inline: 2px;
  }
}
</style>
