// Смешинка «Пельмень»: мягкий 3D-пельмень с лицом, ушками-защипами и настроениями.
// Рисуется процедурно (без моделей): половинка-диск с выдавливанием, защип по дуге, глаза/рот из примитивов.
import * as THREE from 'three';

export function createPelmen() {
  const root = new THREE.Group();
  const body = new THREE.Group();   // всё, что прыгает и мнётся
  root.add(body);

  // тесто: гладкая «подушка»-полумесяц из сферы (купол сверху, почти плоское дно)
  const geo = new THREE.SphereGeometry(1, 72, 48);
  const pos = geo.attributes.position;
  const W = 1.5, H = 1.5, D = 0.78;
  for (let i = 0; i < pos.count; i++) {
    const x = pos.getX(i), y = pos.getY(i), z = pos.getZ(i);
    const up = y >= 0 ? y : y * 0.5;                       // нижняя половина приплюснута
    const taper = 1 - 0.18 * Math.max(0, -y);              // дно чуть уже
    pos.setXYZ(i, x * W * taper, up * H - 0.55, z * D * (0.75 + 0.25 * Math.min(1, Math.abs(Math.cos(Math.asin(Math.max(-1, Math.min(1, y))))))));
  }
  geo.computeVertexNormals();
  const dough = new THREE.MeshStandardMaterial({ color: '#ffe8b4', roughness: 0.5, metalness: 0.0, emissive: '#ffcf8a', emissiveIntensity: 0.28 });
  const doughMesh = new THREE.Mesh(geo, dough);
  body.add(doughMesh);

  // защип: ряд «рубчиков» по дуге купола в плоскости шва (z = 0)
  const pleatMat = new THREE.MeshStandardMaterial({ color: '#ffdd9a', roughness: 0.55, emissive: '#ffcf8a', emissiveIntensity: 0.22 });
  const pg = new THREE.SphereGeometry(1, 14, 10);
  const N = 26;
  for (let i = 0; i <= N; i++) {
    const a = Math.PI * (i / N);
    const m = new THREE.Mesh(pg, pleatMat);
    m.position.set(Math.cos(a) * W * 0.99, Math.sin(a) * H * 0.99 - 0.55, 0);
    m.rotation.z = a;
    m.scale.set(0.085, 0.2, 0.2 + 0.05 * Math.sin(i * 2.1));
    body.add(m);
  }
  // шов по низу: тонкая «губа»
  const seam = new THREE.Mesh(new THREE.TorusGeometry(1, 0.03, 8, 48, Math.PI), pleatMat);
  seam.visible = false;
  body.add(seam);
  const box = new THREE.Box3().setFromObject(doughMesh);

  // лицо
  const face = new THREE.Group();
  face.position.set(0, 0.0, 0.0);
  body.add(face);
  const zFace = D * 1.08;
  const ink = new THREE.MeshStandardMaterial({ color: '#2a1a14', roughness: 0.35 });
  const white = new THREE.MeshBasicMaterial({ color: '#ffffff' });
  const eyeG = new THREE.SphereGeometry(1, 24, 18);
  const eyes = [-1, 1].map((sx) => {
    const g = new THREE.Group();
    g.position.set(sx * 0.5, 0.2, zFace * 0.9);
    const ball = new THREE.Mesh(eyeG, ink);
    ball.scale.set(0.13, 0.17, 0.07);
    const hl = new THREE.Mesh(eyeG, white);
    hl.scale.set(0.04, 0.05, 0.03);
    hl.position.set(0.04 * sx * -1 + 0.03, 0.06, 0.07);
    g.add(ball, hl);
    // «счастливый» прищур ^ ^
    const arc = new THREE.Mesh(new THREE.TorusGeometry(0.13, 0.03, 8, 20, Math.PI), ink);
    arc.visible = false;
    arc.position.set(0, -0.03, 0.02);
    g.add(arc);
    face.add(g);
    return { g, ball, hl, arc };
  });
  const blushMat = new THREE.MeshBasicMaterial({ color: '#ff8fa3', transparent: true, opacity: 0.5, depthWrite: false });
  const blushes = [-1, 1].map((sx) => {
    const b = new THREE.Mesh(new THREE.CircleGeometry(0.17, 24), blushMat.clone());
    b.position.set(sx * 0.88, -0.12, zFace * 0.78);
    b.scale.set(1.2, 0.8, 1);
    face.add(b);
    return b;
  });
  const smile = new THREE.Mesh(new THREE.TorusGeometry(0.2, 0.032, 8, 24, Math.PI), ink);
  smile.rotation.z = Math.PI;
  smile.position.set(0, -0.06, zFace * 0.98);
  face.add(smile);
  const mouthO = new THREE.Mesh(eyeG, new THREE.MeshStandardMaterial({ color: '#7a2230', roughness: 0.5 }));
  mouthO.position.set(0, -0.14, zFace * 0.98);
  mouthO.visible = false;
  face.add(mouthO);

  // состояния
  const st = {
    mood: 'calm', moodT: 0, vy: 0, y: 0, squash: 0, spin: 0, spinV: 0, lean: 0,
    blink: 0, nextBlink: 2, idle: 0, tilt: 0, nextMood: 5,
  };
  function setMood(m, dur) { st.mood = m; st.moodT = dur; }
  function boop() { st.vy = 3.2; st.squash = -0.35; setMood('wow', 0.9); }
  function pet(s) { if (st.mood !== 'wow') setMood('joy', 1.2); st.lean = Math.min(1, st.lean + 0.2 * s); }
  function tickle() { setMood('laugh', 1.6); st.spinV = 9; st.vy = 2.4; }
  function wink() { setMood('wink', 1.0); st.vy = 1.4; }
  function love() { setMood('love', 1.6); st.vy = 1.8; st.lean = 1; }
  function yawn() { setMood('yawn', 1.8); }
  function sad() { setMood('sad', 1.5); st.squash = 0.2; }
  function sleep() { setMood('sleep', 999); }
  function wake() { if (st.mood === 'sleep') { setMood('calm', 0); st.squash = 0.25; } st.idle = 0; }

  function update(dt, t) {
    st.idle += dt;
    if (st.mood !== 'sleep' && st.idle > 9) { sleep(); st.idle = 0; return { event: 'sleep' }; }
    st.moodT -= dt;
    if (st.moodT <= 0 && st.mood !== 'sleep') st.mood = 'calm';
    // сам иногда меняет настроение: подмигнёт, зевнёт, посмотрит с любовью
    let ev = null;
    if (st.mood === 'calm') {
      st.nextMood -= dt;
      if (st.nextMood < 0) {
        st.nextMood = 5 + Math.random() * 4;
        const pick = ['wink', 'love', 'yawn'][Math.floor(Math.random() * 3)];
        if (pick === 'wink') wink(); else if (pick === 'love') love(); else yawn();
        ev = { event: pick };
      }
    }
    // прыжок и пружина
    st.vy -= 14 * dt; st.y += st.vy * dt;
    if (st.y < 0) { st.y = 0; if (st.vy < -1) { st.squash = Math.min(0.4, -st.vy * 0.08); } st.vy = 0; }
    st.squash += (0 - st.squash) * Math.min(1, dt * 9);
    st.spin += st.spinV * dt; st.spinV *= Math.exp(-dt * 2.2);
    // после раскрутки возвращаемся лицом к зрителю (ближайший целый оборот), а не застываем спиной
    if (Math.abs(st.spinV) < 1.2) {
      const home = Math.round(st.spin / (Math.PI * 2)) * Math.PI * 2;
      st.spin += (home - st.spin) * Math.min(1, dt * 5);
      if (Math.abs(home - st.spin) < 0.002) { st.spin = 0; st.spinV = 0; }
    }
    st.lean *= Math.exp(-dt * 2);
    const breath = Math.sin(t * (st.mood === 'sleep' ? 1.1 : 2.2)) * 0.025;
    const laugh = st.mood === 'laugh' ? Math.sin(t * 28) * 0.05 : 0;
    const sy = 1 + breath + st.squash * -1 + laugh;
    const sx = 1 - breath * 0.6 + st.squash * 0.7;
    body.scale.set(sx, sy, 1 + st.squash * 0.3);
    body.position.y = st.y + (sy - 1) * 0.9;
    body.rotation.y = Math.sin(t * 0.7) * 0.12 + st.spin;
    body.rotation.z = Math.sin(t * 1.3) * 0.03 + (st.mood === 'sleep' ? 0.18 : 0) + st.lean * 0.1 * Math.sin(t * 6);
    // моргание
    st.nextBlink -= dt;
    if (st.nextBlink < 0) { st.blink = 0.14; st.nextBlink = 1.6 + Math.random() * 3; }
    st.blink = Math.max(0, st.blink - dt);
    const closed = st.mood === 'sleep' || st.blink > 0;
    const joyEyes = st.mood === 'joy' || st.mood === 'laugh' || st.mood === 'love';
    const winkNow = st.mood === 'wink';
    const sadNow = st.mood === 'sad';
    const yawnNow = st.mood === 'yawn';
    const wow = st.mood === 'wow';
    for (let ei = 0; ei < eyes.length; ei++) {
      const e = eyes[ei];
      const winkEye = winkNow && ei === 0;
      e.arc.visible = joyEyes || st.mood === 'sleep' || winkEye || yawnNow;
      e.arc.rotation.z = st.mood === 'sleep' ? Math.PI : 0;     // сон: дуга вниз
      e.ball.visible = !(joyEyes || st.mood === 'sleep' || winkEye || yawnNow);
      e.hl.visible = e.ball.visible;
      e.ball.scale.y = closed && e.ball.visible ? 0.03 : (wow ? 0.23 : sadNow ? 0.2 : 0.17);
      e.ball.scale.x = wow ? 0.16 : 0.13;
    }
    mouthO.visible = wow || st.mood === 'laugh' || yawnNow;
    mouthO.scale.set(wow ? 0.11 : 0.15, yawnNow ? 0.2 : wow ? 0.14 : 0.09 + Math.abs(Math.sin(t * 22)) * 0.07, 0.05);
    smile.visible = !mouthO.visible;
    smile.rotation.z = sadNow ? 0 : Math.PI;                    // грусть: уголки вниз
    smile.position.y = sadNow ? -0.14 : -0.06;
    smile.scale.set(st.mood === 'joy' ? 1.3 : 1, st.mood === 'joy' ? 1.3 : 1, 1);
    const blushA = st.mood === 'joy' || st.mood === 'laugh' || st.mood === 'love' ? 0.9 : (st.mood === 'sleep' ? 0.35 : 0.5);
    for (const b of blushes) b.material.opacity += (blushA - b.material.opacity) * Math.min(1, dt * 6);
    return ev;
  }

  return { root, body: doughMesh, boop, pet, tickle, wink, love, yawn, sad, wake, update, state: st, resetIdle() { st.idle = 0; wake(); } };
}
