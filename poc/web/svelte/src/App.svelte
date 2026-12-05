<script lang="ts">
  import { onMount } from 'svelte'
  let status = $state('...')
  onMount(async () => { status = (await (await fetch('/ping')).json()).status })
</script>

<p>ping: {status}</p>
