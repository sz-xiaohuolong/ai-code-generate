<script setup lang="ts">
import {
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
  watch,
  type Component,
  type ComponentPublicInstance,
} from 'vue'

export interface GlassSegmentedOption<T extends string = string> {
  value: T
  label?: string
  ariaLabel?: string
  title?: string
  icon?: Component
}

const props = withDefaults(
  defineProps<{
    modelValue: string
    options: GlassSegmentedOption[]
    roleMode?: 'tablist' | 'radiogroup' | 'buttons'
    ariaLabel?: string
    block?: boolean
    iconOnly?: boolean
  }>(),
  {
    roleMode: 'buttons',
    ariaLabel: undefined,
    block: false,
    iconOnly: false,
  },
)

const emit = defineEmits<{
  'update:modelValue': [value: string]
}>()

const containerRef = ref<HTMLElement | null>(null)
const itemRefs = new Map<number, HTMLElement>()
const indicator = ref({ left: 0, width: 0, ready: false })
let resizeObserver: ResizeObserver | null = null

function setItemRef(index: number, el: Element | ComponentPublicInstance | null) {
  if (el instanceof HTMLElement) {
    itemRefs.set(index, el)
  } else {
    itemRefs.delete(index)
  }
}

function updateIndicator() {
  const activeIndex = props.options.findIndex((item) => item.value === props.modelValue)
  const target = activeIndex >= 0 ? itemRefs.get(activeIndex) : undefined
  if (!target || target.offsetWidth <= 0) {
    indicator.value = { left: 0, width: 0, ready: false }
    return
  }
  indicator.value = {
    left: target.offsetLeft,
    width: target.offsetWidth,
    ready: true,
  }
}

function select(value: string) {
  if (value !== props.modelValue) {
    emit('update:modelValue', value)
  }
}

function onKeydown(event: KeyboardEvent, index: number) {
  if (props.roleMode === 'buttons' || props.options.length === 0) return
  const last = props.options.length - 1
  let nextIndex = -1
  if (
    event.key === 'ArrowRight' ||
    (props.roleMode === 'radiogroup' && event.key === 'ArrowDown')
  ) {
    nextIndex = index >= last ? 0 : index + 1
  } else if (
    event.key === 'ArrowLeft' ||
    (props.roleMode === 'radiogroup' && event.key === 'ArrowUp')
  ) {
    nextIndex = index <= 0 ? last : index - 1
  } else if (event.key === 'Home') {
    nextIndex = 0
  } else if (event.key === 'End') {
    nextIndex = last
  }
  if (nextIndex < 0) return
  event.preventDefault()
  const nextOption = props.options[nextIndex]
  if (!nextOption) return
  select(nextOption.value)
  nextTick(() => itemRefs.get(nextIndex)?.focus())
}

watch(
  [() => props.modelValue, () => props.options],
  () => {
    nextTick(updateIndicator)
  },
  { flush: 'post', deep: true },
)

onMounted(() => {
  nextTick(updateIndicator)
  if (typeof ResizeObserver !== 'undefined' && containerRef.value) {
    resizeObserver = new ResizeObserver(() => updateIndicator())
    resizeObserver.observe(containerRef.value)
  }
})

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  resizeObserver = null
})
</script>

<template>
  <div
    ref="containerRef"
    class="glass-segmented"
    :class="{
      'is-block': block,
      'is-icon-only': iconOnly,
      'has-indicator': indicator.ready,
    }"
    :role="roleMode === 'buttons' ? undefined : roleMode"
    :aria-label="ariaLabel"
  >
    <span
      v-show="indicator.ready"
      class="glass-segmented-indicator"
      :style="{
        width: `${indicator.width}px`,
        transform: `translate3d(${indicator.left}px, 0, 0)`,
      }"
      aria-hidden="true"
    />
    <button
      v-for="(option, index) in options"
      :key="option.value"
      :ref="(el) => setItemRef(index, el)"
      type="button"
      class="glass-segmented-item"
      :class="{ active: modelValue === option.value }"
      :role="roleMode === 'tablist' ? 'tab' : roleMode === 'radiogroup' ? 'radio' : undefined"
      :aria-selected="roleMode === 'tablist' ? modelValue === option.value : undefined"
      :aria-checked="roleMode === 'radiogroup' ? modelValue === option.value : undefined"
      :aria-pressed="roleMode === 'buttons' ? modelValue === option.value : undefined"
      :aria-label="option.ariaLabel"
      :title="option.title"
      :tabindex="roleMode === 'buttons' ? 0 : modelValue === option.value ? 0 : -1"
      @click="select(option.value)"
      @keydown="onKeydown($event, index)"
    >
      <component :is="option.icon" v-if="option.icon" class="glass-segmented-icon" />
      <span v-if="option.label" class="glass-segmented-label">{{ option.label }}</span>
    </button>
  </div>
</template>

<style scoped>
.glass-segmented {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 2px;
  padding: 4px;
  background: var(--ui-glass-bg-muted);
  backdrop-filter: var(--ui-glass-blur);
  -webkit-backdrop-filter: var(--ui-glass-blur);
  border: 1px solid var(--ui-glass-border-tint);
  border-radius: 999px;
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.65);
  isolation: isolate;
}

.glass-segmented.is-block {
  display: flex;
  width: 100%;
}

.glass-segmented-indicator {
  position: absolute;
  top: 4px;
  bottom: 4px;
  left: 0;
  z-index: 0;
  pointer-events: none;
  border-radius: 999px;
  background: var(--ui-glass-pill);
  box-shadow: var(--ui-glass-pill-shadow);
  transition:
    transform 260ms cubic-bezier(0.22, 1, 0.36, 1),
    width 260ms cubic-bezier(0.22, 1, 0.36, 1);
  will-change: transform, width;
}

.glass-segmented-item {
  position: relative;
  z-index: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 30px;
  padding: 0 12px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--ui-ink-soft);
  font-size: 13px;
  font-weight: 500;
  white-space: nowrap;
  cursor: pointer;
  transition: color 160ms ease;
}

.glass-segmented.is-block .glass-segmented-item {
  flex: 1;
  min-height: 36px;
}

.glass-segmented.is-icon-only .glass-segmented-item {
  width: 32px;
  height: 30px;
  padding: 0;
  font-size: 14px;
}

.glass-segmented-item:hover {
  color: var(--ui-ink);
}

.glass-segmented-item.active {
  color: var(--ui-accent);
}

.glass-segmented:not(.has-indicator) .glass-segmented-item.active {
  background: var(--ui-glass-pill);
  box-shadow: var(--ui-glass-pill-shadow);
}

.glass-segmented-item:focus-visible {
  outline: 2px solid var(--ui-accent);
  outline-offset: 2px;
}

@media (hover: none) {
  .glass-segmented-item {
    min-height: 36px;
  }
  .glass-segmented.is-icon-only .glass-segmented-item {
    width: 36px;
    height: 36px;
  }
}

@media (max-width: 959px), (hover: none), (pointer: coarse) {
  .glass-segmented.is-block .glass-segmented-item {
    height: auto;
    min-height: 44px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .glass-segmented-indicator,
  .glass-segmented-item {
    transition: none;
  }
}
</style>
