class VoiceCapture extends AudioWorkletProcessor {
  constructor({ processorOptions }) {
    super()
    this.chunk = new Int16Array(3200)
    this.length = 0
    this.total = 0
    this.limit = sampleRate * processorOptions.maxSeconds
    this.finished = false
    this.port.onmessage = () => this.finish()
  }

  flush() {
    if (!this.length) return
    const samples = this.chunk.slice(0, this.length)
    this.port.postMessage({ pcm: samples.buffer }, [samples.buffer])
    this.length = 0
  }

  finish() {
    if (this.finished) return
    this.finished = true
    this.flush()
    this.port.postMessage({ finished: true })
  }

  process(inputs) {
    if (this.finished) return false
    const channel = inputs[0]?.[0]
    if (!channel) return true

    const count = Math.min(channel.length, this.limit - this.total)
    for (let i = 0; i < count; i++) {
      const sample = Math.max(-1, Math.min(1, channel[i]))
      this.chunk[this.length++] = sample * (sample < 0 ? 32768 : 32767)
      if (this.length === this.chunk.length) this.flush()
    }
    this.total += count
    if (this.total === this.limit) this.finish()
    return !this.finished
  }
}

registerProcessor('voice-capture', VoiceCapture)
