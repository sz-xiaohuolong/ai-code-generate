<script setup lang="ts">
import { computed } from 'vue'
import { renderMessageMarkdown } from '@/utils/messageMarkdown'
import 'highlight.js/styles/github-dark.css'

const props = defineProps<{ content: string }>()
const rendered = computed(() => renderMessageMarkdown(props.content))
</script>

<template>
  <div class="markdown-body" v-html="rendered" />
</template>
