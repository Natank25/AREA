<script setup lang="ts">
import { ref, onMounted } from 'vue'
const status = ref('...')
onMounted(async () => { status.value = (await (await fetch('/ping')).json()).status })
</script>

<template><p>ping: {{ status }}</p></template>
