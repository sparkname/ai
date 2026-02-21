<script setup lang="ts">
import { ref, watch, onMounted, onUnmounted } from 'vue'

const props = defineProps<{
  analyser: AnalyserNode | null
  active: boolean
  color?: string
}>()

const canvas = ref<HTMLCanvasElement | null>(null)
let animationId: number | null = null

function draw() {
  if (!canvas.value || !props.analyser || !props.active) {
    if (animationId) {
      cancelAnimationFrame(animationId)
      animationId = null
    }
    return
  }

  if (!canvas.value) return
  const ctx = canvas.value.getContext('2d')
  if (!ctx) return

  const bufferLength = props.analyser.frequencyBinCount
  const dataArray = new Uint8Array(bufferLength)

  function renderFrame() {
    if (!props.active || !props.analyser) return

    animationId = requestAnimationFrame(renderFrame)
    props.analyser.getByteTimeDomainData(dataArray)

    if (!canvas.value) return
    const width = canvas.value.width
    const height = canvas.value.height

    ctx!.clearRect(0, 0, width, height)
    ctx!.lineWidth = 2
    ctx!.strokeStyle = props.color || '#6366f1'
    ctx!.beginPath()

    const sliceWidth = width * 1.0 / bufferLength
    let x = 0

    for (let i = 0; i < bufferLength; i++) {
      const dataValue = dataArray[i] ?? 128
      const v = dataValue / 128.0
      const y = v * height / 2

      if (i === 0) {
        ctx!.moveTo(x, y)
      } else {
        ctx!.lineTo(x, y)
      }

      x += sliceWidth
    }

    ctx!.lineTo(width, height / 2)
    ctx!.stroke()
  }

  renderFrame()
}

watch(() => props.active, (newVal) => {
  if (newVal) {
    draw()
  } else {
    if (animationId) {
      cancelAnimationFrame(animationId)
      animationId = null
    }
    // Clear canvas
    const ctx = canvas.value?.getContext('2d')
    if (ctx && canvas.value) {
      ctx.clearRect(0, 0, canvas.value.width, canvas.value.height)
    }
  }
})

// Handle resize or initial draw if active immediately
onMounted(() => {
  if (props.active) {
    draw()
  }
})

onUnmounted(() => {
  if (animationId) {
    cancelAnimationFrame(animationId)
  }
})
</script>

<template>
  <div class="visualizer-container">
    <canvas ref="canvas" width="600" height="100"></canvas>
  </div>
</template>

<style scoped>
.visualizer-container {
  width: 100%;
  height: 100px;
  display: flex;
  justify-content: center;
  align-items: center;
}

canvas {
  width: 100%;
  height: 100%;
}
</style>
