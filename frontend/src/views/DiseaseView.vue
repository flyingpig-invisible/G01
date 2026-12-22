<template>
  <div>
    <PageHeader title="疾病分类" subtitle="慢性病主数据，资料与问答均按分类组织">
      <button v-if="userStore.isAdmin" class="btn btn--primary" @click="openForm()">新增分类</button>
    </PageHeader>

    <div class="card">
      <table class="table">
        <thead>
          <tr>
            <th>编码</th>
            <th>名称</th>
            <th class="hide-sm">说明</th>
            <th>排序</th>
            <th>已发布资料</th>
            <th>状态</th>
            <th v-if="userStore.isAdmin">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="d in list" :key="d.id">
            <td class="mono">{{ d.diseaseCode }}</td>
            <td>{{ d.diseaseName }}</td>
            <td class="hide-sm muted">{{ d.description || '-' }}</td>
            <td>{{ d.sortNo }}</td>
            <td>{{ d.publishedCount }}</td>
            <td>
              <span :class="['tag', d.status === 1 ? 'tag--green' : 'tag--gray']">{{ d.status === 1 ? '启用' : '停用' }}</span>
            </td>
            <td v-if="userStore.isAdmin">
              <div class="row" style="gap: 6px">
                <button class="btn btn--sm" @click="openForm(d)">编辑</button>
                <button class="btn btn--sm" @click="toggle(d)">{{ d.status === 1 ? '停用' : '启用' }}</button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <div v-if="list.length === 0" class="empty">暂无分类</div>
    </div>

    <div v-if="showForm" class="modal-mask" @click.self="showForm = false">
      <div class="modal">
        <h3>{{ form.id ? '编辑分类' : '新增分类' }}</h3>
        <div class="field" style="margin-top: 14px">
          <label class="field-label">疾病编码<span class="required">*</span></label>
          <input v-model.trim="form.diseaseCode" class="input" :disabled="!!form.id" placeholder="如 HTN" />
        </div>
        <div class="field">
          <label class="field-label">疾病名称<span class="required">*</span></label>
          <input v-model.trim="form.diseaseName" class="input" placeholder="如 高血压" />
        </div>
        <div class="field">
          <label class="field-label">说明</label>
          <input v-model.trim="form.description" class="input" />
        </div>
        <div class="field">
          <label class="field-label">排序</label>
          <input v-model.number="form.sortNo" type="number" class="input" />
        </div>
        <div class="row" style="justify-content: flex-end">
          <button class="btn" @click="showForm = false">取消</button>
          <button class="btn btn--primary" @click="save">保存</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { diseaseApi } from '../api'
import { ElMessage } from '../api/toast'
import { useUserStore } from '../store/user'
import PageHeader from '../components/PageHeader.vue'

const userStore = useUserStore()
const list = ref([])
const showForm = ref(false)
const form = reactive({ id: null, diseaseCode: '', diseaseName: '', description: '', sortNo: 99 })

async function load() {
  list.value = await diseaseApi.list()
}

function openForm(d) {
  if (d) {
    Object.assign(form, { id: d.id, diseaseCode: d.diseaseCode, diseaseName: d.diseaseName, description: d.description, sortNo: d.sortNo })
  } else {
    Object.assign(form, { id: null, diseaseCode: '', diseaseName: '', description: '', sortNo: 99 })
  }
  showForm.value = true
}

async function save() {
  if (!form.diseaseCode || !form.diseaseName) {
    ElMessage.error('编码和名称必填')
    return
  }
  try {
    if (form.id) {
      await diseaseApi.update(form.id, form)
    } else {
      await diseaseApi.create(form)
    }
    ElMessage.success('保存成功')
    showForm.value = false
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

async function toggle(d) {
  try {
    await diseaseApi.changeStatus(d.id, d.status === 1 ? 0 : 1)
    ElMessage.success('操作成功')
    await load()
  } catch (e) {
    // 拦截器已提示
  }
}

onMounted(load)
</script>

<style scoped>
.mono {
  font-family: ui-monospace, Consolas, monospace;
  font-size: 12px;
  color: var(--muted);
}

.modal-mask {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 32, 0.42);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 100;
}

.modal {
  width: 460px;
  max-width: calc(100vw - 40px);
  background: #fff;
  border-radius: 12px;
  padding: 22px;
}
</style>