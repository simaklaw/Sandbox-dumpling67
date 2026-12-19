import Phaser from 'phaser';
import { AudioBus } from './Audio';
export const W = 360, H = 780;
export abstract class SceneBase extends Phaser.Scene {
  audio!: AudioBus;
  protected abstract assetKeys: { audio: string[]; svg: Record<string, string> };
  preload() {
    AudioBus.queue(this, this.assetKeys.audio);
    Object.entries(this.assetKeys.svg).forEach(([k, p]) => this.load.svg(k, p));
  }
  init() { this.audio = new AudioBus(this); }
  protected addHome() {
    this.load.svg('home', 'assets/svg/ui/home.svg');
    this.load.once('complete', () => {
      const b = this.add.image(W / 2, H * 0.96, 'home').setDisplaySize(44, 44).setDepth(1000).setInteractive({ useHandCursor: true });
      b.on('pointerdown', () => this.tweens.add({ targets: b, scale: 0.92 * b.scale, duration: 90, yoyo: true }));
      b.on('pointerup', () => this.scene.start('Hub'));
      // Расширенная зона касания 56x56
      (b.input!.hitArea as Phaser.Geom.Rectangle).setTo(-6, -6, 56 / b.scale + 12, 56 / b.scale + 12);
    });
    this.load.start();
  }
  /** Принцип «всё интерактивно»: вешает реакцию на любой спрайт */
  protected makeTappable(o: Phaser.GameObjects.Image, sound: string, onTap?: () => void) {
    o.setInteractive();
    o.on('pointerdown', () => {
      this.audio.play(sound);
      this.tweens.add({ targets: o, scaleX: o.scaleX * 0.94, scaleY: o.scaleY * 0.94, duration: 80, yoyo: true });
      onTap?.();
    });
  }
  shutdown() { this.sound.stopAll(); }
}
