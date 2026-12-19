// Пул голосов поверх Phaser Sound. Предзагрузка по игре, лимит одновременных голосов.
import Phaser from 'phaser';
export class AudioBus {
  private voices: Phaser.Sound.BaseSound[] = [];
  muted = false;
  constructor(private scene: Phaser.Scene, private maxVoices = 16) {}
  /** Вызывать в preload() игры: audio('xylophone_1', 'assets/audio/xylophone_1.ogg') */
  static queue(scene: Phaser.Scene, keys: string[], base = 'assets/audio/') {
    keys.forEach(k => scene.load.audio(k, [`${base}${k}.ogg`]));
  }
  play(key: string, opts: { rate?: number; volume?: number; detune?: number } = {}) {
    if (this.muted) return;
    this.voices = this.voices.filter(v => v.isPlaying);
    if (this.voices.length >= this.maxVoices) this.voices.shift()?.stop();
    const s = this.scene.sound.add(key, { volume: opts.volume ?? 1, rate: opts.rate ?? 1, detune: opts.detune ?? 0 });
    s.once('complete', () => s.destroy());
    s.play(); this.voices.push(s);
  }
  /** Питч от скорости (спиннер, вентилятор): detune в центах */
  static detuneFromSpeed(v: number, max = 1) { return Math.min(1, v / max) * 1200; }
}
