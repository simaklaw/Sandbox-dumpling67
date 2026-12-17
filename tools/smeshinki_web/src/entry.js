// Смешинка «Мочи-Пуф» (из репозитория simaklaw/Smeschinki) для WebView игры.
// Без камеры, сети, OrbitControls и панели настроек: гладим пальцем, тап — «буп».
// Звук и вибрация — через мост window.AndroidSmesh (если он есть), остальное делает Kotlin.
import * as THREE from 'three';
import { createBlobCreature } from './blobCreature.js';
import { createGPUFurSystem } from './furSystem.js';
import { createPelmen } from './pelmen.js';

export const PRESETS = [
  { baseColor: '#5e2bff', tipColor: '#ff9ec7', furLength: 0.31, furDensity: 0.62, roughness: 0.77, specular: 0.24, clumping: 0.35, curliness: 0.23 },
  { baseColor: '#7c3f14', tipColor: '#fde68a', furLength: 0.30, furDensity: 0.72, roughness: 0.77, specular: 0.24, clumping: 0.48, curliness: 0.40 },
  { baseColor: '#131638', tipColor: '#67e8f9', furLength: 0.29, furDensity: 0.72, roughness: 0.77, specular: 0.24, clumping: 0.44, curliness: 0.15 },
  { baseColor: '#1e4631', tipColor: '#bbf7d0', furLength: 0.30, furDensity: 0.70, roughness: 0.77, specular: 0.24, clumping: 0.5, curliness: 0.5 },
];

const bridge = () => (typeof window.AndroidSmesh !== 'undefined' ? window.AndroidSmesh : null);
const call = (name, ...a) => { try { const b = bridge(); if (b && b[name]) b[name](...a); } catch (e) { /* звук — best-effort */ } };

const container = document.getElementById('canvas-container');
const sim = { ...PRESETS[0], keyColor: '#fff7ed', lightAngle: -74, lightIntensity: 1.35, rimIntensity: 1.35, windStrength: 0.7, gpuFurEnabled: false };

const renderer = new THREE.WebGLRenderer({ antialias: false, powerPreference: 'high-performance', alpha: true });
let dpr = Math.min(window.devicePixelRatio || 1, 2);
renderer.setPixelRatio(dpr);
renderer.setSize(window.innerWidth, window.innerHeight);
renderer.toneMapping = THREE.ACESFilmicToneMapping;
renderer.toneMappingExposure = 1.08;
container.appendChild(renderer.domElement);

const scene = new THREE.Scene();
const camera = new THREE.PerspectiveCamera(42, window.innerWidth / window.innerHeight, 0.1, 80);

const keyLight = new THREE.DirectionalLight('#fff7ed', sim.lightIntensity * 1.4);
scene.add(keyLight);
const rimLight = new THREE.DirectionalLight('#c4b5fd', sim.rimIntensity * 1.2);
rimLight.position.set(-2.4, 1.8, -3.2);
scene.add(rimLight);
scene.add(new THREE.HemisphereLight('#f5d0fe', '#1e1b4b', 0.85));

const creature = createBlobCreature();
scene.add(creature.root);
const furSystem = createGPUFurSystem(creature.bodyGeometry, sim);
creature.root.add(furSystem.shellMesh);
creature.root.add(furSystem.strandMesh);

const pelmen = createPelmen();
pelmen.root.visible = false;
scene.add(pelmen.root);
let pelMode = false, tapCount = 0, tapT = 0;

const fallbackTex = new THREE.DataTexture(new Float32Array(4 * 4 * 4), 4, 4, THREE.RGBAFormat, THREE.FloatType);
fallbackTex.needsUpdate = true;

function applyLighting() {
  const rad = (sim.lightAngle * Math.PI) / 180;
  const lx = Math.sin(rad) * 2.8, ly = 2.1, lz = Math.cos(rad) * 2.8;
  keyLight.position.set(lx, ly, lz);
  keyLight.intensity = sim.lightIntensity * 1.35;
  const u = furSystem.sharedUniforms;
  u.uKeyLightColor.value.set(sim.keyColor);
  u.uKeyLightDir.value.set(lx, ly, lz).normalize();
  u.uKeyLightIntensity.value = sim.lightIntensity;
  u.uRimIntensity.value = sim.rimIntensity;
  u.uWindStrength.value = sim.windStrength;
  creature.skinMaterial.color.set(sim.baseColor).multiplyScalar(0.55);
}

function frame() {
  const narrow = window.innerWidth / Math.max(1, window.innerHeight) < 0.8;
  const zoom = narrow ? Math.max(1.5, Math.min(2.1, 0.9 / Math.max(0.42, window.innerWidth / window.innerHeight))) : 1.0;
  camera.position.set(0, 0.5, 6.4 * zoom);
  camera.lookAt(0, 0.05, 0);
  camera.aspect = window.innerWidth / Math.max(1, window.innerHeight);
  camera.updateProjectionMatrix();
}
frame();
applyLighting();

window.setSkin = (i) => {
  if (i === 4) { pelMode = true; creature.root.visible = false; pelmen.root.visible = true; pelmen.boop(); pelmen.resetIdle(); call('pelEmotion', 'hello'); return; }
  pelMode = false; creature.root.visible = true; pelmen.root.visible = false;
  const p = PRESETS[((i % PRESETS.length) + PRESETS.length) % PRESETS.length];
  Object.assign(sim, p);
  const u = furSystem.sharedUniforms;
  u.uBaseColor.value.set(p.baseColor);
  u.uTipColor.value.set(p.tipColor);
  u.uFurLength.value = p.furLength;
  u.uClumping.value = p.clumping;
  u.uCurliness.value = p.curliness;
  furSystem.updateDensity(p.furDensity);
  applyLighting();
  creature.triggerBoop();
  boop = 1;
};
window.setSkin(0);

// указатель: гладим и «бупаем»
const ray = new THREE.Raycaster();
const ndc = new THREE.Vector2(0, 0);
const local = new THREE.Vector3(0, 0, 2), prevLocal = new THREE.Vector3(0, 0, 2), vel = new THREE.Vector3();
let over = false, down = { x: 0, y: 0, t: 0 }, boop = 0, lastPet = 0, petAcc = 0;
function hit(e) {
  ndc.x = (e.clientX / window.innerWidth) * 2 - 1;
  ndc.y = -(e.clientY / window.innerHeight) * 2 + 1;
  ray.setFromCamera(ndc, camera);
  return ray.intersectObject(pelMode ? pelmen.body : creature.bodyMesh, false);
}
window.addEventListener('pointermove', (e) => {
  const h = hit(e);
  if (h.length) {
    prevLocal.copy(local);
    local.copy(h[0].point);
    (pelMode ? pelmen.root : creature.root).worldToLocal(local);
    if (pelMode) pelmen.resetIdle();
    if (over) {
      vel.subVectors(local, prevLocal).multiplyScalar(32);
      petAcc += vel.length();
      const now = performance.now();
      if (petAcc > 14 && now - lastPet > 160) { if (pelMode) { pelmen.pet(Math.min(1, petAcc / 60)); call('pelEmotion', 'joy'); } else call('pet', Math.min(1, petAcc / 60)); petAcc = 0; lastPet = now; }
    }
    over = true;
  } else { over = false; vel.multiplyScalar(0.5); }
});
window.addEventListener('pointerdown', (e) => { down = { x: e.clientX, y: e.clientY, t: performance.now() }; pointerMoveGuard(e); });
function pointerMoveGuard(e) { const h = hit(e); over = h.length > 0; if (over) { local.copy(h[0].point); creature.root.worldToLocal(local); } }
window.addEventListener('pointerup', (e) => {
  if (Math.hypot(e.clientX - down.x, e.clientY - down.y) < 8 && hit(e).length) {
    if (pelMode) {
      const now = performance.now();
      tapCount = now - tapT < 900 ? tapCount + 1 : 1; tapT = now;
      pelmen.resetIdle();
      if (tapCount >= 4) { pelmen.tickle(); call('pelEmotion', 'laugh'); tapCount = 0; }
      else {
        const r = Math.random();
        if (r < 0.2) { pelmen.wink(); call('pelEmotion', 'wink'); }
        else if (r < 0.35) { pelmen.sad(); call('pelEmotion', 'sad'); }
        else { pelmen.boop(); call('pelEmotion', 'wow'); }
      }
    } else { creature.triggerBoop(); boop = 1; call('boop'); }
  }
  over = false;
});
window.addEventListener('resize', () => { renderer.setPixelRatio(dpr); renderer.setSize(window.innerWidth, window.innerHeight); frame(); });
window.addEventListener('contextmenu', (e) => e.preventDefault());

// лёгкая шерсть: слежение за кадрами, при просадке снижаем DPR
const clock = new THREE.Clock();
let t = 0, slow = 0;
const inertiaD = new THREE.Vector3(), inertiaV = new THREE.Vector3(), force = new THREE.Vector3();
function animate() {
  requestAnimationFrame(animate);
  const dt = Math.min(clock.getDelta(), 0.033);
  t += dt;
  if (dt > 0.03) { if (++slow > 40 && dpr > 1) { dpr = 1; renderer.setPixelRatio(1); slow = 0; } } else slow = Math.max(0, slow - 1);
  boop *= Math.exp(-dt * 2.8);
  vel.multiplyScalar(Math.exp(-dt * 12));
  if (pelMode) {
    const ev = pelmen.update(dt, t);
    if (ev) call('pelEmotion', ev.event);
  }
  creature.update(dt, ndc, camera.position, false);
  force.set(0, -0.32, 0).addScaledVector(creature.animState.velocity, -1.65);
  if (over) force.addScaledVector(vel, 0.85);
  force.addScaledVector(inertiaD, -24);
  inertiaV.addScaledVector(force, dt).multiplyScalar(Math.exp(-5.5 * dt));
  inertiaD.addScaledVector(inertiaV, dt);
  if (inertiaD.lengthSq() > 0.64) inertiaD.normalize().multiplyScalar(0.8);
  const u = furSystem.sharedUniforms;
  u.uPhysicsTex.value = fallbackTex;
  u.uTime.value = t;
  u.uPointerLocalPos.value.copy(local);
  u.uPointerActive.value = over ? 1 : 0;
  u.uWebGLInertia.value.copy(inertiaD);
  u.uBoopShockwave.value = boop;
  renderer.render(scene, camera);
}
animate();
call('ready');
