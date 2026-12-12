<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage, ElMessageBox, ElNotification, ElPopover, ElRadio, ElUpload } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import AppBackdrop from '@/components/common/AppBackdrop.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import GlassPanel from '@/components/common/GlassPanel.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import ErrorState from '@/components/common/ErrorState.vue'
import LoadingSkeleton from '@/components/common/LoadingSkeleton.vue'
import PaginationBar from '@/components/common/PaginationBar.vue'

const buttons = [
  { name: '主操作', props: { type: 'primary' } },
  { name: '次操作', props: {} },
  { name: '描边', props: { type: 'primary', plain: true } },
  { name: '文字', props: { type: 'primary', text: true } },
  { name: '链接', props: { type: 'primary', link: true } },
  { name: '危险', props: { type: 'danger' } },
  { name: '移除', props: { type: 'danger', link: true } },
] as const
const dialog = ref(false)
const checked = ref(true)
const reminders = ref(true)
const mode = ref('text')
const job = ref('')
const name = ref('')
const answer = ref('')
const retries = ref(0)
const actions = ref(0)

function confirm() {
  void ElMessageBox.confirm('确定要离开本次练习吗？', '离开练习', {
    cancelButtonText: '取消',
    confirmButtonText: '离开',
  }).catch(() => undefined)
}
</script>

<template>
  <AppBackdrop />
  <main>
    <AppPageHeader
      title="面试练习手册 · 公共组件"
      description="NG1 测试夹具，所有内容均为合成样例。"
    />
    <section class="grid">
      <GlassPanel hoverable>亚麻面板 <span class="text-muted">辅助说明</span></GlassPanel>
      <GlassPanel tone="strong" hoverable>明亮纸面</GlassPanel>
      <GlassPanel tone="subtle" :padded="false" class="unpadded">无内边距</GlassPanel>
      <GlassPanel tone="brand" hoverable>
        <strong>本周练习</strong>
        <p class="text-muted">复盘上次练习</p>
        <el-button link type="primary">继续</el-button>
        <GlassPanel tone="subtle"><span class="text-muted">嵌套说明</span></GlassPanel>
      </GlassPanel>
    </section>
    <section class="card">
      <div
        v-for="state in ['ready', 'disabled', 'loading']"
        :key="state"
        class="row"
        :data-state="state"
      >
        <el-button
          v-for="item in buttons"
          :key="item.name"
          v-bind="item.props"
          :disabled="state === 'disabled'"
          :loading="state === 'loading'"
          @click="actions++"
        >
          {{ item.name }}
        </el-button>
      </div>
      <output>已操作 {{ actions }} 次</output>
    </section>
    <section class="glass-surface glass-surface--strong controls">
      <el-form label-position="top" class="grid">
        <el-form-item label="姓名"
          ><el-input v-model="name" placeholder="请输入姓名"
        /></el-form-item>
        <el-form-item label="岗位">
          <el-select v-model="job" placeholder="选择岗位">
            <el-option label="后端开发" value="backend" />
            <el-option label="移动开发" value="mobile" disabled />
          </el-select>
        </el-form-item>
        <el-form-item label="回答" error="请补充回答"
          ><el-input v-model="answer" type="textarea"
        /></el-form-item>
        <el-form-item label="禁用"><el-input disabled model-value="只读样例" /></el-form-item>
        <el-form-item label="材料">
          <ElUpload drag :auto-upload="false">选择文件</ElUpload>
        </el-form-item>
        <el-form-item label="状态">
          <div class="row">
            <el-checkbox v-model="checked">复盘</el-checkbox>
            <el-switch v-model="reminders" aria-label="提示" />
            <el-radio-group v-model="mode">
              <ElRadio value="text">文字</ElRadio>
              <ElRadio value="audio" disabled>语音</ElRadio>
            </el-radio-group>
          </div>
        </el-form-item>
        <el-form-item label="不可编辑">
          <el-select disabled model-value="fixed" aria-label="固定岗位">
            <el-option value="fixed" label="固定岗位" />
          </el-select>
          <div class="row">
            <el-checkbox disabled :model-value="true">已确认</el-checkbox>
            <el-switch disabled aria-label="已关闭" />
            <ElUpload disabled :auto-upload="false" drag>不可上传</ElUpload>
          </div>
        </el-form-item>
      </el-form>
      <div class="row">
        <el-tag
          v-for="type in ['primary', 'success', 'warning', 'danger', 'info'] as const"
          :key="type"
          :type="type"
        >
          {{ type }}
        </el-tag>
      </div>
      <el-config-provider :locale="zhCn">
        <PaginationBar :page="2" :size="10" :total="123" />
      </el-config-provider>
      <div class="row">
        <el-dropdown trigger="click">
          <el-button>菜单</el-button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item>个人中心</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
        <el-tooltip content="查看练习详情" trigger="click"><el-button>提示</el-button></el-tooltip>
        <ElPopover content="下次练习计划" trigger="click">
          <template #reference><el-button>计划</el-button></template>
        </ElPopover>
        <el-button @click="dialog = true">对话框</el-button>
        <el-button @click="confirm">确认框</el-button>
        <el-button @click="ElMessage.success('保存成功')">消息</el-button>
        <el-button
          @click="ElNotification({ title: '练习提醒', message: '复盘时间到了', type: 'warning' })"
        >
          通知
        </el-button>
      </div>
      <el-dialog v-model="dialog" title="本周练习" width="460px" append-to-body>
        查看本周复盘内容
        <template #footer><el-button @click="dialog = false">返回</el-button></template>
      </el-dialog>
    </section>
    <section class="grid">
      <EmptyState title="暂无练习" action-text="开始练习" @action="actions++" />
      <ErrorState
        :message="'读取失败，已重试 ' + retries + ' 次'"
        trace-id="ng1-example-0123456789abcdef0123456789abcdef"
        @retry="retries++"
      />
      <LoadingSkeleton :rows="3" />
      <div v-loading="true" element-loading-text="正在载入" class="card mask" />
    </section>
  </main>
</template>

<style scoped>
main {
  position: relative;
  max-width: 1100px;
  margin: auto;
  padding: 20px;
}
.unpadded {
  display: grid;
  place-items: center;
  min-height: 56px;
}
.grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 290px), 1fr));
  gap: 16px;
}
section {
  margin-block: 24px;
}
.row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding-block: 8px;
}
.row :deep(.el-button) {
  margin: 0;
}
.controls {
  padding: 20px;
}
.mask {
  min-height: 140px;
}
</style>
