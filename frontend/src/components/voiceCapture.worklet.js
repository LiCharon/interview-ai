class VoiceCapture extends AudioWorkletProcessor {
  constructor({ processorOptions }) {
    super()
    this.samples = new Int16Array(sampleRate * processorOptions.maxSeconds)
    this.length = 0
    this.finished = false
    this.port.onmessage = () => this.finish()
  }

  finish() {
    if (this.finished) return
    this.finished = true
    this.port.postMessage({ samples: this.samples, length: this.length }, [this.samples.buffer])
  }

  process(inputs) {
    if (this.finished) return false
    const channel = inputs[0]?.[0]
    if (!channel) return true

    const count = Math.min(channel.length, this.samples.length - this.length)
    for (let i = 0; i < count; i++) {
      const sample = Math.max(-1, Math.min(1, channel[i]))
      this.samples[this.length + i] = sample * (sample < 0 ? 32768 : 32767)
    }
    this.length += count
    if (this.length === this.samples.length) this.finish()
    return !this.finished
  }
}

registerProcessor('voice-capture', VoiceCapture)
