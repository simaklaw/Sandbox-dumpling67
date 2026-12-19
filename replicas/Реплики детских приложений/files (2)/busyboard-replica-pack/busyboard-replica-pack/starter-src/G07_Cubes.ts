// Эталонная игра №2: Matter-физика. Параметры из data/game_params.json и mechanics/physics.md.
import Phaser from 'phaser';
import { SceneBase, W, H } from './SceneBase';
export class G07_Cubes extends SceneBase {
  constructor() { super('g07_cubes'); }
  protected assetKeys = { audio: ['thud_1', 'thud_2', 'thud_3'], svg: Object.fromEntries([...Array(10).keys()].map(d => [`cube${d}`, `assets/svg/digits/cube_${d}.svg`])) };
  create() {
    this.cameras.main.setBackgroundColor('#fce5bb');
    const floor = H * 0.9, side = W * 0.12;
    this.matter.world.setBounds(0, 0, W, floor);
    for (let d = 0; d < 10; d++) {
      const img = this.matter.add.image(40 + (d % 5) * 62, floor - 60 - Math.floor(d / 5) * 60, `cube${d}`, undefined, {
        restitution: 0.25, friction: 0.6, frictionAir: 0.01, density: 0.002, chamfer: { radius: 8 },
      } as any);
      img.setDisplaySize(side * 1.08, side * 1.08).setAngle(Phaser.Math.Between(-20, 20)).setInteractive();
      img.on('pointerdown', () => {
        // голос цифры: audio/voice/<lang>/num_<d>.ogg, пока заглушка
        this.audio.play(`thud_${Phaser.Math.Between(1, 3)}`);
        img.setVelocity(Phaser.Math.FloatBetween(-2, 2), -7);
        img.setAngularVelocity(Phaser.Math.FloatBetween(-0.2, 0.2));
      });
    }
    this.matter.world.on('collisionstart', (_e: any, a: any, b: any) => {
      const v = Math.hypot(a.velocity.x - b.velocity.x, a.velocity.y - b.velocity.y);
      if (v > 3) this.audio.play(`thud_${Phaser.Math.Between(1, 3)}`, { volume: Math.min(1, v / 10) });
    });
    window.addEventListener('devicemotion', this.onShake);
    this.addHome();
  }
  private onShake = (e: DeviceMotionEvent) => {
    const a = e.accelerationIncludingGravity; if (!a) return;
    if (Math.hypot(a.x ?? 0, a.y ?? 0, a.z ?? 0) > 25)
      this.matter.world.getAllBodies().forEach(b => (b as any).gameObject && this.matter.body.applyForce(b, b.position, { x: Phaser.Math.FloatBetween(-.03, .03), y: -.04 }));
  };
  shutdown() { window.removeEventListener('devicemotion', this.onShake); super.shutdown(); }
}
