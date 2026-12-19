import Phaser from 'phaser';
import games from '../data/games.json';
import hub from '../data/hub_layout.json';
import { W } from './SceneBase';
// Вертикальный шахматный список 2 колонки. Инерционный скролл, виртуализация.
export class HubScene extends Phaser.Scene {
  constructor() { super('Hub'); }
  private cards: Phaser.GameObjects.Container[] = [];
  private scrollY = 0; private vel = 0; private dragging = false; private maxScroll = 0;
  create() {
    const cw = W * hub.card_width_pct / 100, ch = cw, gap = hub.gap;
    const x0 = (W - 2 * cw - gap) / 2;
    games.slice().sort((a, b) => a.order - b.order).forEach((g, i) => {
      const col = i % 2, row = Math.floor(i / 2);
      const y = row * (ch + gap) + (col ? ch * hub.stagger_offset_pct / 100 : 0) + 24;
      const c = this.add.container(x0 + col * (cw + gap) + cw / 2, y + ch / 2);
      // стикер-заглушка из SVG: this.load.svg(`s_${g.id}`, g.sticker) в Boot
      const t = this.add.rectangle(0, 0, cw, ch, 0xffffff, 0.6).setStrokeStyle(4, 0xffffff);
      c.add(t); c.setSize(cw, ch).setInteractive();
      c.on('pointerup', () => { if (Math.abs(this.vel) < 1) this.scene.start(g.id); });
      this.tweens.add({ targets: c, angle: { from: -hub.idle_wobble_deg, to: hub.idle_wobble_deg }, yoyo: true, repeat: -1,
        duration: Phaser.Math.Between(...hub.idle_wobble_period_s as [number, number]) * 500, delay: Math.random() * 1500, ease: 'Sine.inOut' });
      this.cards.push(c);
    });
    this.maxScroll = Math.max(0, Math.ceil(games.length / 2) * (ch + gap) + ch * 0.5 - this.scale.height + 120);
    this.input.on('pointerdown', () => { this.dragging = true; this.vel = 0; });
    this.input.on('pointerup', () => { this.dragging = false; });
    this.input.on('pointermove', (p: Phaser.Input.Pointer) => { if (this.dragging) { this.vel = p.velocity.y / 60; this.scrollY -= p.y - p.prevPosition.y; } });
  }
  update() {
    if (!this.dragging) { this.scrollY -= this.vel; this.vel *= 0.94; if (Math.abs(this.vel) < 0.05) this.vel = 0; }
    this.scrollY = Phaser.Math.Clamp(this.scrollY, 0, this.maxScroll);
    this.cameras.main.scrollY = this.scrollY;
  }
}
