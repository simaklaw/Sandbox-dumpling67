// Эталонная игра №1 (high confidence): 8 пластин, свайп = глиссандо.
import { SceneBase, W } from './SceneBase';
const BARS = [8, 7, 6, 5, 4, 3, 2, 1]; // сверху вниз: короткая(высокая) -> длинная(низкая)
export class G04_Xylophone extends SceneBase {
  constructor() { super('g04_xylophone'); }
  protected assetKeys = {
    audio: BARS.map(i => `xylophone_${i}`),
    svg: Object.fromEntries(BARS.map(i => [`bar${i}`, `assets/svg/instruments/xylo_bar_${i}.svg`])),
  };
  private last = -1;
  create() {
    this.cameras.main.setBackgroundColor('#fce5bb');
    const top = 220, step = 58;
    BARS.forEach((n, idx) => {
      const img = this.add.image(W / 2, top + idx * step, `bar${n}`).setInteractive();
      img.setData('note', n);
      img.on('pointerdown', () => this.hit(img));
    });
    // свайп: pointerover при зажатом пальце
    this.input.on('gameobjectover', (p: Phaser.Input.Pointer, o: Phaser.GameObjects.Image) => { if (p.isDown) this.hit(o); });
    this.addHome();
  }
  private hit(o: Phaser.GameObjects.Image) {
    const n = o.getData('note') as number; if (n === this.last) return; this.last = n;
    this.audio.play(`xylophone_${n}`);
    this.tweens.add({ targets: o, scaleY: 0.94, duration: 80, yoyo: true });
    this.time.delayedCall(120, () => (this.last = -1));
  }
}
