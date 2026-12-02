import * as THREE from '../claw/three.module.min.js';
import { GLTFLoader } from './GLTFLoader.js';

const PHASE_NIGHT_END = 2.0;
const PHASE_MAGIC_END = 3.2;
const PHASE_JUMP_END = 4.5;
const INTRO_LENGTH = 6.0;
const ASSET_FILES = Object.freeze({
  puzik: 'models/puzik.glb',
  teddy: 'models/teddy.glb',
  pelmen: 'models/pelmen.glb',
  room: 'models/room.glb',
  logo: 'models/logo.glb',
  backdrop: 'models/backdrop.glb',
});
const renderMode = new URLSearchParams(location.search).get('render');
const stage = document.getElementById('stage');
const isStillRender = renderMode === 'logo' || renderMode === 'icon';
const CAPTURE_MATTE = 0xff00ff;
if (isStillRender) {
  // Capture opaque frames: SwiftShader/WebGL alpha blending can corrupt GLB geometry.
  const matte = '#ff00ff';
  document.documentElement.style.background = matte;
  document.body.style.background = matte;
  stage.style.background = matte;
}
let renderer;
let scene;
let camera;
let started = false;
let finished = false;
let startTime = 0;
let modelRefs = {};
let vfxRoot;
let vfxMaterialMaps = [];
let backgroundColor;
let lights = {};
let composition;
let nightRoom;
let heroes;
let backdropBalloonMaterial;
let puzikWaveHand;

const clamp01 = (v) => Math.max(0, Math.min(1, v));
const smooth = (a, b, v) => {
  const t = clamp01((v - a) / (b - a));
  return t * t * (3 - 2 * t);
};
const easeOut = (v) => 1 - Math.pow(1 - clamp01(v), 3);
const mix = (a, b, t) => a + (b - a) * t;
const event = (name) => {
  try { window.Intro?.onIntroEvent(name); } catch (_) { /* WebView bridge may be absent in render-only preview. */ }
};
const color = (hex) => new THREE.Color(hex);

function fitModel(root, target, dimension = 'y') {
  root.updateMatrixWorld(true);
  const bounds = new THREE.Box3().setFromObject(root);
  const size = bounds.getSize(new THREE.Vector3());
  const center = bounds.getCenter(new THREE.Vector3());
  const divisor = Math.max(size.x, size.y, size.z, 0.0001);
  const scale = target / (size[dimension] || divisor);
  const fittedRoot = new THREE.Group();
  fittedRoot.name = `${root.name || 'GLB'} fit parent`;
  fittedRoot.add(root);
  fittedRoot.scale.setScalar(scale);
  fittedRoot.position.copy(center).multiplyScalar(-scale);
  fittedRoot.updateMatrixWorld(true);
  return { root: fittedRoot, size: size.multiplyScalar(scale), scale };
}

function prepareFade(root) {
  const materials = [];
  root.traverse((node) => {
    if (!node.isMesh || !node.material) return;
    const source = Array.isArray(node.material) ? node.material : [node.material];
    const clones = source.map((material) => {
      const copy = material.clone();
      materials.push({
        material: copy,
        opacity: copy.opacity,
        transparent: copy.transparent,
        depthWrite: copy.depthWrite,
      });
      return copy;
    });
    node.material = Array.isArray(node.material) ? clones : clones[0];
  });
  return (amount) => {
    const alpha = clamp01(amount);
    for (const item of materials) {
      item.material.opacity = item.opacity * alpha;
      item.material.transparent = alpha < 0.999 || item.transparent;
      item.material.depthWrite = alpha < 0.999 ? false : item.depthWrite;
    }
  };
}

function buildArmRig(root, shoulderFraction = 0.47) {
  const meshes = [];
  root.traverse((node) => {
    if (!node.isMesh || !node.geometry?.attributes?.position) return;
    node.geometry = node.geometry.clone();
    node.frustumCulled = false;
    const geometry = node.geometry;
    // Meshy/glTF can interleave vec3 positions/normals with a 4-value stride.
    // The procedural rig writes packed vec3 arrays, so unpack via accessors first.
    for (const name of ['position', 'normal']) {
      const source = geometry.getAttribute(name);
      if (!source) continue;
      const values = new Float32Array(source.count * 3);
      for (let i = 0; i < source.count; i++) {
        const offset = i * 3;
        values[offset] = source.getX(i);
        values[offset + 1] = source.getY(i);
        values[offset + 2] = source.getZ(i);
      }
      geometry.setAttribute(name, new THREE.BufferAttribute(values, 3));
    }
    geometry.computeBoundingBox();
    const box = geometry.boundingBox;
    const spanX = Math.max(box.max.x - box.min.x, 0.001);
    const spanY = Math.max(box.max.y - box.min.y, 0.001);
    const halfX = spanX * 0.5;
    const centerX = (box.max.x + box.min.x) * 0.5;
    const shoulderY = box.min.y + spanY * shoulderFraction;
    const pos = geometry.attributes.position;
    const normal = geometry.attributes.normal;
    if (!normal) return;
    const basePos = new Float32Array(pos.array);
    const baseNormal = new Float32Array(normal.array);
    const arms = [[], []];
    for (let i = 0; i < pos.count; i++) {
      const x = basePos[i * 3] - centerX;
      const y = basePos[i * 3 + 1];
      const absX = Math.abs(x) / halfX;
      const yFrac = (y - box.min.y) / spanY;
      const sideWeight = smooth(0.27, 0.53, absX) * (1 - smooth(0.91, 1.15, absX));
      const bandWeight = smooth(0.30, 0.40, yFrac) * (1 - smooth(0.63, 0.78, yFrac));
      const weight = sideWeight * bandWeight;
      if (weight > 0.02) arms[x >= 0 ? 0 : 1].push([i, weight]);
    }
    meshes.push({ geometry, pos, normal, basePos, baseNormal, arms, centerX, shoulderX: halfX * 0.30, shoulderY });
  });

  return (angleRight, angleLeft = angleRight) => {
    for (const item of meshes) {
      const { pos, normal, basePos, baseNormal, arms, centerX, shoulderX, shoulderY } = item;
      for (let side = 0; side < 2; side++) {
        const angle = side === 0 ? angleRight : -angleLeft;
        for (const [i, weight] of arms[side]) {
          const o = i * 3;
          const a = angle * weight;
          const c = Math.cos(a);
          const s = Math.sin(a);
          const pivotX = centerX + (side === 0 ? shoulderX : -shoulderX);
          const dx = basePos[o] - pivotX;
          const dy = basePos[o + 1] - shoulderY;
          pos.array[o] = pivotX + dx * c - dy * s;
          pos.array[o + 1] = shoulderY + dx * s + dy * c;
          pos.array[o + 2] = basePos[o + 2];
          const nx = baseNormal[o];
          const ny = baseNormal[o + 1];
          normal.array[o] = nx * c - ny * s;
          normal.array[o + 1] = nx * s + ny * c;
          normal.array[o + 2] = baseNormal[o + 2];
        }
      }
      pos.needsUpdate = true;
      normal.needsUpdate = true;
    }
  };
}

function cubic(a, b, c, d, t) {
  const u = 1 - t;
  return new THREE.Vector3()
    .addScaledVector(a, u * u * u)
    .addScaledVector(b, 3 * u * u * t)
    .addScaledVector(c, 3 * u * t * t)
    .addScaledVector(d, t * t * t);
}

function makeAtlasMap(baseTexture, x, y, width, height) {
  const texture = baseTexture.clone();
  texture.repeat.set(width / 1024, height / 1024);
  texture.offset.set(x / 1024, 1 - (y + height) / 1024);
  texture.needsUpdate = true;
  vfxMaterialMaps.push(texture);
  return texture;
}

function createParticles(baseTexture) {
  vfxRoot = new THREE.Group();
  vfxRoot.name = 'VFX stars, ribbons, and sparkles from user sprite sheet';
  vfxRoot.visible = !isStillRender;
  composition.add(vfxRoot);
  const atlas = {
    star: makeAtlasMap(baseTexture, 15, 10, 225, 225),
    ribbonRed: makeAtlasMap(baseTexture, 18, 255, 85, 145),
    ribbonBlue: makeAtlasMap(baseTexture, 122, 270, 64, 74),
    ribbonGreen: makeAtlasMap(baseTexture, 247, 284, 72, 112),
    dust: makeAtlasMap(baseTexture, 18, 630, 220, 190),
    burstGold: makeAtlasMap(baseTexture, 18, 836, 165, 184),
    burstBlue: makeAtlasMap(baseTexture, 185, 836, 165, 184),
    burstPink: makeAtlasMap(baseTexture, 353, 836, 165, 184),
  };
  const kinds = ['star', 'dust', 'ribbonRed', 'burstGold', 'ribbonBlue', 'star', 'dust', 'ribbonGreen', 'burstBlue', 'ribbonRed', 'burstPink', 'star'];
  for (let i = 0; i < 48; i++) {
    const kind = kinds[i % kinds.length];
    const ribbon = kind.startsWith('ribbon');
    const burst = kind.startsWith('burst');
    const aspect = kind === 'ribbonRed' ? 1.55 : kind === 'ribbonBlue' ? 0.92 : kind === 'ribbonGreen' ? 1.50 : kind === 'dust' ? 0.84 : 1.0;
    const material = new THREE.SpriteMaterial({
      map: atlas[kind],
      color: 0xffffff,
      transparent: true,
      opacity: 0,
      depthWrite: false,
      depthTest: true,
      blending: ribbon ? THREE.NormalBlending : THREE.AdditiveBlending,
      toneMapped: false,
    });
    const sprite = new THREE.Sprite(material);
    const scale = ribbon ? 0.12 + (i % 4) * 0.018 : burst ? 0.20 + (i % 4) * 0.025 : kind === 'dust' ? 0.13 + (i % 4) * 0.018 : 0.19 + (i % 4) * 0.025;
    sprite.scale.set(scale, scale * aspect, 1);
    sprite.renderOrder = 12;
    sprite.userData = {
      kind,
      seed: i * 12.9898,
      angle: (i / 48) * Math.PI * 2,
      radius: 0.32 + (i % 8) * 0.13,
      speed: 1.0 + (i % 5) * 0.16,
      drift: 0.24 + (i % 7) * 0.045,
      baseScale: scale,
      aspect,
      spin: (i % 2 ? 1 : -1) * (ribbon ? 1.4 : 0.55),
    };
    vfxRoot.add(sprite);
  }
  vfxRoot.renderOrder = 10;
}

function createPuzikWaveHand(puzik) {
  const hand = new THREE.Group();
  hand.name = 'Puzik greeting hand';
  hand.position.set(-puzik.bounds.x * 0.43, -0.04, puzik.bounds.z * 0.52 + 0.08);
  hand.visible = false;
  const palmMaterial = new THREE.MeshBasicMaterial({ color: 0x83dc45, side: THREE.DoubleSide, transparent: true, opacity: 0, depthWrite: false, toneMapped: false });
  const fingerMaterial = new THREE.MeshBasicMaterial({ color: 0x8be64b, side: THREE.DoubleSide, transparent: true, opacity: 0, depthWrite: false, toneMapped: false });
  const palm = new THREE.Mesh(new THREE.SphereGeometry(1, 16, 12), palmMaterial);
  palm.position.set(0.035, 0.035, 0);
  palm.scale.set(0.095, 0.105, 0.045);
  hand.add(palm);
  for (const [x, y, width] of [[-0.045, 0.132, 0.021], [-0.012, 0.158, 0.020], [0.023, 0.148, 0.020], [0.057, 0.122, 0.019]]) {
    const finger = new THREE.Mesh(new THREE.SphereGeometry(1, 12, 8), fingerMaterial);
    finger.position.set(x, y, 0);
    finger.scale.set(width, 0.060, 0.038);
    hand.add(finger);
  }
  const thumb = new THREE.Mesh(new THREE.SphereGeometry(1, 12, 8), fingerMaterial);
  thumb.position.set(0.105, 0.015, 0);
  thumb.scale.set(0.055, 0.085, 0.040);
  thumb.rotation.z = -0.58;
  hand.add(thumb);
  hand.userData.materials = [palmMaterial, fingerMaterial];
  puzik.wrapper.add(hand);
  return hand;
}

async function loadModel(loader, key, target, dimension = 'y') {
  const gltf = await loader.loadAsync(ASSET_FILES[key]);
  const wrapper = new THREE.Group();
  wrapper.name = `${key} parent`;
  const modelRoot = gltf.scene;
  const fit = fitModel(modelRoot, target, dimension);
  wrapper.add(fit.root);
  return { key, wrapper, root: modelRoot, bounds: fit.size, gltf, setOpacity: prepareFade(modelRoot) };
}

function layoutModel(asset, x, y, z) {
  asset.wrapper.position.set(x, y, z);
}

function addBackdropBalloonCorrection(backdrop) {
  // The source backdrop has one combined mesh; this left balloon samples cloud/red atlas islands.
  const material = new THREE.MeshBasicMaterial({
    color: 0x39a9df,
    side: THREE.DoubleSide,
    toneMapped: false,
    transparent: true,
    opacity: 0,
    depthWrite: false,
  });
  const balloon = new THREE.Mesh(new THREE.SphereGeometry(1, 32, 24), material);
  balloon.name = 'Corrected solid-blue left backdrop balloon';
  balloon.position.set(-1.65, -0.18, -0.18);
  balloon.scale.set(0.34, 0.36, 0.10);
  backdrop.wrapper.add(balloon);
  backdropBalloonMaterial = material;
}

function resize() {
  if (!renderer || !camera) return;
  const width = Math.max(1, stage.clientWidth);
  const height = Math.max(1, stage.clientHeight);
  const aspect = width / height;
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 1.35));
  renderer.setSize(width, height, false);
  if (renderMode === 'logo') {
    const viewH = 5.75;
    camera.top = viewH / 2;
    camera.bottom = -viewH / 2;
    camera.left = -(viewH * aspect) / 2;
    camera.right = (viewH * aspect) / 2;
  } else if (renderMode === 'icon') {
    const viewH = 2.65;
    camera.top = viewH / 2;
    camera.bottom = -viewH / 2;
    camera.left = -viewH / 2;
    camera.right = viewH / 2;
  } else {
    const viewH = Math.max(7.2, 4.25 / aspect);
    camera.top = viewH / 2;
    camera.bottom = -viewH / 2;
    camera.left = -(viewH * aspect) / 2;
    camera.right = (viewH * aspect) / 2;
  }
  camera.updateProjectionMatrix();
  if (composition) {
    const visibleWidth = camera.right - camera.left;
    const fit = renderMode === 'logo' ? 1 : renderMode === 'icon' ? 1 : Math.min(1, visibleWidth / 4.25);
    composition.scale.setScalar(fit);
  }
}

function createLighting() {
  scene = new THREE.Scene();
  backgroundColor = new THREE.Color(0x101c49);
  scene.background = backgroundColor;
  lights.hemi = new THREE.HemisphereLight(0xd4e6ff, 0x19213c, 0.72);
  scene.add(lights.hemi);
  lights.key = new THREE.DirectionalLight(0xfff2dc, 1.15);
  lights.key.position.set(3.5, 5, 6);
  scene.add(lights.key);
  lights.window = new THREE.DirectionalLight(0x79a9ff, 1.25);
  lights.window.position.set(-4, 3.5, -2);
  scene.add(lights.window);
  lights.lamp = new THREE.PointLight(0xffa94d, 1.35, 5.0, 2);
  lights.lamp.position.set(1.0, 0.25, 0.25);
  scene.add(lights.lamp);
  lights.pelmen = new THREE.PointLight(0xffcf62, 1.9, 4.2, 1.8);
  lights.pelmen.position.set(0, -0.10, 0.3);
  scene.add(lights.pelmen);
  lights.day = new THREE.DirectionalLight(0xffffff, 0.0);
  lights.day.position.set(-2, 4, 7);
  scene.add(lights.day);
}

function createRenderer() {
  renderer = new THREE.WebGLRenderer({
    alpha: false,
    antialias: false,
    powerPreference: 'low-power',
    preserveDrawingBuffer: isStillRender,
  });
  renderer.outputColorSpace = THREE.SRGBColorSpace;
  renderer.toneMapping = THREE.ACESFilmicToneMapping;
  renderer.toneMappingExposure = 1.2;
  renderer.setClearColor(isStillRender ? CAPTURE_MATTE : 0x000000, 1);
  stage.appendChild(renderer.domElement);
  camera = new THREE.OrthographicCamera(-2, 2, 3.5, -3.5, 0.1, 100);
  camera.position.set(0, 0.25, 12);
  camera.lookAt(0, 0, 0);
  resize();
  window.addEventListener('resize', resize, { passive: true });
}

function initialLayout() {
  composition = new THREE.Group();
  composition.name = 'Final logo parent group';
  scene.add(composition);

  nightRoom = new THREE.Group();
  nightRoom.name = 'Night room diorama parent group';
  composition.add(nightRoom);

  heroes = new THREE.Group();
  heroes.name = 'Character parent group';
  composition.add(heroes);

  const backdrop = modelRefs.backdrop;
  const logo = modelRefs.logo;
  const room = modelRefs.room;
  const puzik = modelRefs.puzik;
  const teddy = modelRefs.teddy;
  const pelmen = modelRefs.pelmen;

  nightRoom.add(room.wrapper);
  room.wrapper.position.set(0, -1.32, -0.9);
  room.wrapper.rotation.y = -0.11;
  room.wrapper.rotation.x = -0.02;

  composition.add(backdrop.wrapper);
  composition.add(logo.wrapper);
  backdrop.wrapper.position.set(0, 1.25, -2.15);
  logo.wrapper.position.set(0, 0.15, -0.15);
  backdrop.wrapper.visible = false;
  logo.wrapper.visible = false;
  backdrop.setOpacity(0);
  logo.setOpacity(0);
  addBackdropBalloonCorrection(backdrop);

  heroes.add(puzik.wrapper, pelmen.wrapper, teddy.wrapper);
  // Phase-one positions: all three rest on the rug/crib area in front of the room diorama.
  layoutModel(puzik, -0.72, -1.23, 1.2);
  layoutModel(pelmen, 0.00, 0.10, 1.05);
  layoutModel(teddy, 0.72, -1.23, 1.15);
  puzik.wrapper.scale.multiplyScalar(0.82);
  pelmen.wrapper.scale.multiplyScalar(0.78);
  teddy.wrapper.scale.multiplyScalar(0.82);
  puzik.wrapper.rotation.z = -0.68;
  teddy.wrapper.rotation.z = 0.64;
  pelmen.wrapper.rotation.z = 0.06;
  pelmen.wrapper.add(lights.pelmen);
  lights.pelmen.position.set(0, 0.0, 0.4);

  // Final row: Puzik left, golden pelmen center, teddy right, all grouped under the brand parent.
  puzik.wrapper.userData.final = new THREE.Vector3(-1.20, -1.52, 1.05);
  pelmen.wrapper.userData.final = new THREE.Vector3(0.00, -1.50, 1.08);
  teddy.wrapper.userData.final = new THREE.Vector3(1.20, -1.52, 1.02);
  backdrop.wrapper.userData.finalY = 1.35;
  logo.wrapper.userData.finalY = 0.14;

  modelRefs.room.setOpacity(1);
  createParticles(modelRefs.vfxTexture);
}

function jumpPosition(from, to, t, lift = 1.7, depth = 0.9) {
  const control1 = from.clone().add(new THREE.Vector3(0, lift, depth * 0.45));
  const control2 = to.clone().add(new THREE.Vector3(0, lift * 0.76, depth));
  return cubic(from, control1, control2, to, t);
}

function setProgress(t) {
  const day = smooth(PHASE_NIGHT_END, PHASE_MAGIC_END, t);
  if (scene.background && scene.background.isColor) {
    scene.background.copy(color(0x101c49)).lerp(color(0x8bcdf1), day);
  }
  lights.hemi.intensity = mix(0.72, 1.9, day);
  lights.key.intensity = mix(1.15, 2.6, day);
  lights.window.intensity = mix(1.25, 0.22, day);
  lights.lamp.intensity = mix(1.35, 0.18, smooth(2.1, 3.0, t));
  lights.day.intensity = 2.35 * day;
  lights.pelmen.intensity = t < 2 ? 1.55 + 0.35 * Math.sin(t * 3.2) : 2.0 + 1.1 * Math.sin(t * 9.0) * (1 - smooth(2.8, 3.5, t));

  const roomFade = 1 - smooth(2.95, PHASE_MAGIC_END, t);
  nightRoom.visible = roomFade > 0.005;
  modelRefs.room.setOpacity(roomFade);
  roomFade && (nightRoom.position.y = -0.08 * smooth(2.4, PHASE_MAGIC_END, t));

  const wake = smooth(1.95, 2.25, t);
  const flight = smooth(2.05, PHASE_MAGIC_END, t);
  const jump = isStillRender ? 1 : smooth(PHASE_MAGIC_END, PHASE_JUMP_END, t);
  const bob = Math.sin(t * 2.8) * 0.035;

  const puzik = modelRefs.puzik;
  const teddy = modelRefs.teddy;
  const pelmen = modelRefs.pelmen;
  const backdrop = modelRefs.backdrop;
  const logo = modelRefs.logo;
  const pzStart = new THREE.Vector3(-0.72, -1.23 + bob, 1.2);
  const tdStart = new THREE.Vector3(0.72, -1.23 - bob, 1.15);
  const plStart = new THREE.Vector3(0, 0.10 + bob, 1.05);
  const centerFlight = new THREE.Vector3(0, -0.90 + (1 - easeOut(flight)) * 1.0, 1.75);

  if (t < PHASE_MAGIC_END) {
    puzik.wrapper.position.copy(pzStart);
    teddy.wrapper.position.copy(tdStart);
    puzik.wrapper.rotation.z = mix(-0.68, -0.20, wake);
    teddy.wrapper.rotation.z = mix(0.64, 0.18, wake);
    const breathe = 1 + 0.025 * Math.sin(t * 3.2);
    puzik.wrapper.scale.setScalar(0.82 * breathe);
    teddy.wrapper.scale.setScalar(0.82 * breathe);
    pelmen.wrapper.position.copy(plStart.lerp(centerFlight, flight));
    const pulse = 0.78 + 0.08 * Math.sin(t * 4.0) + (1 - wake) * 0.03;
    pelmen.wrapper.scale.setScalar(pulse);
    pelmen.wrapper.rotation.z = 0.06 + 0.09 * wake;
  } else {
    const pzFrom = new THREE.Vector3(-0.72, -1.23, 1.2);
    const tdFrom = new THREE.Vector3(0.72, -1.23, 1.15);
    const plFrom = new THREE.Vector3(0, -0.90, 1.75);
    for (const [asset, from] of [[puzik, pzFrom], [teddy, tdFrom], [pelmen, plFrom]]) {
      asset.wrapper.position.copy(jumpPosition(from, asset.wrapper.userData.final, jump, 1.45, 1.0));
    }
    puzik.wrapper.scale.setScalar(0.82 + 0.18 * jump);
    teddy.wrapper.scale.setScalar(0.82 + 0.18 * jump);
    pelmen.wrapper.scale.setScalar(0.78 + 0.22 * jump + Math.max(0, Math.sin(jump * Math.PI)) * 0.08);
    puzik.wrapper.rotation.z = -0.20 * (1 - jump) + Math.sin(t * 5.5) * 0.035;
    teddy.wrapper.rotation.z = 0.18 * (1 - jump) + Math.sin(t * 5.1) * 0.025;
    pelmen.wrapper.rotation.z = 0.12 * (1 - jump);
  }

  const waveIn = smooth(4.86, 5.18, t);
  const waveOut = smooth(5.82, 5.98, t);
  // Keep the character mesh intact; a separate hand gives Puzik a clean final wave.
  if (puzikWaveHand) {
    const handOpacity = waveIn * (1 - waveOut);
    puzikWaveHand.visible = handOpacity > 0.005;
    puzikWaveHand.rotation.z = 0.08 + Math.sin((t - 5.10) * Math.PI * 4.8) * 0.36 * (1 - waveOut);
    puzikWaveHand.rotation.x = Math.sin((t - 5.10) * Math.PI * 4.8) * 0.10 * (1 - waveOut);
    puzikWaveHand.userData.materials.forEach((material) => { material.opacity = handOpacity; });
  }
  const teddyWave = isStillRender ? 0.85 : (0.62 + 0.22 * Math.sin(t * 9.5)) * smooth(3.15, 4.25, t);
  teddy.poseArms(teddyWave, 0.18 * smooth(3.15, 4.25, t));

  const logoIn = smooth(PHASE_MAGIC_END, PHASE_JUMP_END, t);
  backdrop.wrapper.visible = isStillRender || logoIn > 0.001;
  logo.wrapper.visible = isStillRender || logoIn > 0.001;
  const bounce = logoIn < 1 ? 0.14 * Math.sin(logoIn * Math.PI * 1.7) * (1 - logoIn) : 0;
  backdrop.wrapper.position.y = backdrop.wrapper.userData.finalY + (1 - easeOut(logoIn)) * 1.6;
  logo.wrapper.position.y = logo.wrapper.userData.finalY + (1 - easeOut(logoIn)) * 0.65 + bounce;
  backdrop.wrapper.scale.setScalar(1.0 * (0.88 + 0.12 * easeOut(logoIn)));
  logo.wrapper.scale.setScalar(1.0 * (0.62 + 0.38 * easeOut(logoIn)) + Math.max(0, bounce));
  modelRefs.backdrop.setOpacity(isStillRender ? 1 : logoIn);
  modelRefs.logo.setOpacity(isStillRender ? 1 : logoIn);
  if (backdropBalloonMaterial) backdropBalloonMaterial.opacity = isStillRender ? 1 : logoIn;

  const fxStart = smooth(1.98, 2.22, t);
  const fxOut = 1 - smooth(5.18, 5.98, t);
  const burstIn = smooth(PHASE_MAGIC_END, 3.55, t);
  const fallIn = smooth(4.24, 4.54, t);
  const fallTime = Math.max(0, t - 4.30);
  vfxRoot.children.forEach((sprite, index) => {
    const data = sprite.userData;
    const magicT = Math.max(0, t - PHASE_NIGHT_END);
    const angle = data.angle + magicT * (2.3 + data.speed);
    const radius = data.radius * (0.18 + 0.82 * smooth(PHASE_NIGHT_END, PHASE_MAGIC_END, t));
    const alpha = data.kind.startsWith('ribbon') ? 0.92 : data.kind === 'dust' ? 0.66 : 0.90;
    const twinkle = 0.72 + 0.28 * (0.5 + 0.5 * Math.sin(t * 7.0 + data.seed));
    if (t < PHASE_MAGIC_END) {
      sprite.position.set(-0.05 + Math.cos(angle) * radius, -0.72 + Math.sin(angle) * radius * 0.66, -0.38 + (index % 3) * 0.015);
    } else if (t < 4.48) {
      const spread = 0.22 + easeOut(burstIn) * (0.82 + (index % 4) * 0.15);
      sprite.position.set(-0.05 + Math.cos(data.angle) * spread, -0.62 + Math.sin(data.angle) * spread * 0.72, -0.38 + (index % 3) * 0.015);
    } else {
      const lane = (index % 16) / 16;
      const side = index % 2 === 0 ? -1 : 1;
      const fallX = side * (2.18 + lane * 0.58) + Math.sin(data.angle + fallTime * data.speed) * 0.12;
      const fallY = 1.08 - fallTime * data.drift * 1.25;
      const burstX = -0.05 + Math.cos(data.angle) * (1.04 + (index % 4) * 0.12);
      const burstY = -0.62 + Math.sin(data.angle) * (0.78 + (index % 3) * 0.10);
      sprite.position.set(
        mix(burstX, fallX, fallIn),
        mix(burstY, fallY, fallIn),
        -0.38 + (index % 4) * 0.01
      );
    }
    const burstScale = data.kind.startsWith('burst') ? 1 + 0.38 * burstIn : 1 + 0.12 * burstIn;
    const lifeScale = mix(0.55, 1, fxStart) * mix(0.68, 1, fxOut) * burstScale;
    sprite.scale.set(data.baseScale * lifeScale, data.baseScale * data.aspect * lifeScale, 1);
    sprite.material.opacity = clamp01(fxStart * fxOut * alpha * twinkle);
    sprite.material.rotation = data.angle + t * data.spin;
  });
}

function renderOnce() {
  renderer.render(scene, camera);
  window.renderReady = true;
  console.info('INTRO_RENDER_READY');
}

function finish(eventName) {
  if (finished) return;
  finished = true;
  event(eventName);
}

async function boot() {
  try {
    createRenderer();
    createLighting();
    const loader = new GLTFLoader();
    const textureLoader = new THREE.TextureLoader();
    const [puzik, teddy, pelmen, room, logo, backdrop, vfxTexture] = await Promise.all([
      loadModel(loader, 'puzik', 1.42),
      loadModel(loader, 'teddy', 1.42),
      loadModel(loader, 'pelmen', 1.42),
      loadModel(loader, 'room', 3.78, 'x'),
      loadModel(loader, 'logo', 3.82, 'x'),
      loadModel(loader, 'backdrop', 4.05, 'x'),
      textureLoader.loadAsync('vfx/vfx-sheet.png'),
    ]);
    vfxTexture.colorSpace = THREE.SRGBColorSpace;
    vfxTexture.generateMipmaps = false;
    vfxTexture.minFilter = THREE.LinearFilter;
    modelRefs = { puzik, teddy, pelmen, room, logo, backdrop, vfxTexture };
    for (const asset of [puzik, teddy, pelmen, room, logo, backdrop]) asset.root.traverse((node) => { if (node.isMesh) node.material = new THREE.MeshBasicMaterial({ map: node.material.map || null, color: node.material.color || 0xffffff, side: THREE.DoubleSide, transparent: node.material.transparent, opacity: node.material.opacity }); });
    modelRefs.puzik.poseArms = () => {};
    // Teddy is a single unrigged mesh; vertex-weighted arm bending can split its silhouette.
    modelRefs.teddy.poseArms = () => {};
    initialLayout();
    puzikWaveHand = createPuzikWaveHand(puzik);

    if (renderMode === 'icon') {
      scene.background = new THREE.Color(CAPTURE_MATTE);
      nightRoom.visible = false;
      modelRefs.backdrop.wrapper.visible = false;
      modelRefs.logo.wrapper.visible = false;
      modelRefs.teddy.wrapper.visible = false;
      modelRefs.pelmen.wrapper.visible = false;
      modelRefs.puzik.wrapper.position.set(0, 0.03, 1.1);
      modelRefs.puzik.wrapper.rotation.z = 0;
      modelRefs.puzik.wrapper.scale.setScalar(1.0);
      modelRefs.puzik.poseArms(0, 0);
      lights.hemi.intensity = 1.9;
      lights.key.intensity = 2.5;
      lights.window.intensity = 0.6;
      lights.lamp.intensity = 0;
      lights.day.intensity = 1.2;
      resize();
      renderOnce();
      return;
    }

    if (renderMode === 'logo') {
      scene.background = new THREE.Color(CAPTURE_MATTE);
      nightRoom.visible = false;
      modelRefs.puzik.wrapper.position.copy(modelRefs.puzik.wrapper.userData.final);
      modelRefs.pelmen.wrapper.position.copy(modelRefs.pelmen.wrapper.userData.final);
      modelRefs.teddy.wrapper.position.copy(modelRefs.teddy.wrapper.userData.final);
      modelRefs.puzik.wrapper.rotation.z = 0;
      modelRefs.teddy.wrapper.rotation.z = 0;
      modelRefs.pelmen.wrapper.rotation.z = 0;
      modelRefs.backdrop.wrapper.visible = true;
      modelRefs.logo.wrapper.visible = true;
      modelRefs.backdrop.wrapper.position.y = modelRefs.backdrop.wrapper.userData.finalY;
      modelRefs.logo.wrapper.position.y = modelRefs.logo.wrapper.userData.finalY;
      modelRefs.backdrop.setOpacity(1);
      modelRefs.logo.setOpacity(1);
      setProgress(PHASE_JUMP_END + 0.3);
      // setProgress animates the background for runtime; keep the still-render matte opaque.
      scene.background.setHex(CAPTURE_MATTE);
      resize();
      renderOnce();
      return;
    }

    started = true;
    startTime = performance.now();
    let lastEvent = -1;
    const animate = (now) => {
      if (finished) return;
      const t = Math.min(INTRO_LENGTH, Math.max(0, (now - startTime) / 1000));
      if (t >= 0.36 && lastEvent < 0) { lastEvent = 0; event('sleep_note'); }
      if (t >= PHASE_NIGHT_END && lastEvent < 1) { lastEvent = 1; event('wake_note'); event('magic'); }
      if (t >= 2.82 && lastEvent < 2) { lastEvent = 2; event('burst'); }
      if (t >= PHASE_MAGIC_END && lastEvent < 3) { lastEvent = 3; event('reveal'); }
      setProgress(t);
      renderer.render(scene, camera);
      if (t >= INTRO_LENGTH) { finish('complete'); return; }
      requestAnimationFrame(animate);
    };
    requestAnimationFrame(animate);
    renderer.domElement.addEventListener('pointerdown', () => finish('skip'), { passive: true });
    renderer.domElement.addEventListener('webglcontextlost', (e) => {
      e.preventDefault();
      finish('failed');
    }, { once: true });
  } catch (error) {
    console.error('Intro asset or WebGL load failed', error);
    window.introError = String(error);
    finish('failed');
  }
}

boot();
