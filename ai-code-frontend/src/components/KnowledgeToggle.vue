<script setup lang="ts">
defineProps<{ modelValue: boolean; disabled?: boolean }>()
const emit = defineEmits<{ 'update:modelValue': [value: boolean] }>()
</script>

<template>
  <div class="knowledge-choice">
    <label class="knowledge-switch" :class="{ 'is-checked': modelValue, 'is-disabled': disabled }">
      <input
        type="checkbox"
        :checked="modelValue"
        :disabled="disabled"
        @change="emit('update:modelValue', ($event.target as HTMLInputElement).checked)"
      />
      <span>使用个人知识库</span>
    </label>
    <RouterLink class="knowledge-manage-link" to="/knowledge">管理资料</RouterLink>
    <p v-if="modelValue">
      检索全部可用资料；无相关内容时停止生成。相关片段会发送给当前配置的生成模型。
    </p>
  </div>
</template>

<style scoped>
.knowledge-choice {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 10px;
  padding: 4px 0;
  font-size: 13px;
}

.knowledge-switch {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 36px;
  padding: 0 12px 0 10px;
  border-radius: 999px;
  border: 1px solid var(--ui-line);
  background: var(--ui-glass-bg-muted);
  backdrop-filter: var(--ui-glass-blur);
  -webkit-backdrop-filter: var(--ui-glass-blur);
  box-shadow:
    var(--ui-shadow-xs),
    inset 0 0 0 1px rgba(255, 255, 255, 0.72);
  cursor: pointer;
  color: var(--ui-ink-soft);
  font-weight: 500;
  user-select: none;
  transition:
    background-color 180ms ease,
    border-color 180ms ease,
    color 180ms ease,
    box-shadow 180ms ease;
}

.knowledge-switch:hover:not(.is-disabled) {
  color: var(--ui-ink);
  border-color: var(--ui-accent-border);
  background: var(--ui-glass-bg-strong);
}

.knowledge-switch.is-checked {
  color: var(--ui-accent);
  background: rgba(239, 246, 255, 0.9);
  border-color: var(--ui-accent-border);
  box-shadow: var(--ui-glass-pill-shadow);
}

.knowledge-switch.is-disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.knowledge-switch:has(input:focus-visible) {
  outline: 2px solid var(--ui-accent);
  outline-offset: 2px;
}

.knowledge-switch input {
  width: 15px;
  height: 15px;
  margin: 0;
  accent-color: var(--ui-accent);
  cursor: inherit;
}

.knowledge-switch input:focus-visible {
  outline: none;
}

.knowledge-manage-link {
  display: inline-flex;
  align-items: center;
  min-height: 32px;
  padding: 0 8px;
  border-radius: 999px;
  color: var(--ui-accent);
  font-weight: 500;
  transition:
    background-color 160ms ease,
    color 160ms ease;
}

.knowledge-manage-link:hover {
  background: var(--ui-accent-soft);
  color: var(--ui-accent-hover);
}

.knowledge-choice p {
  flex-basis: 100%;
  margin: 0;
  color: var(--ui-ink-soft);
  font-size: 12px;
  line-height: 1.5;
}

@media (hover: none) {
  .knowledge-switch,
  .knowledge-manage-link {
    min-height: 40px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .knowledge-switch,
  .knowledge-manage-link {
    transition: none;
  }
}
</style>
