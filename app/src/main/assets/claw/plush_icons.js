/**
 * Рисованные мордочки для интерфейса «Хваталки» (WebView).
 *
 * Зачем: системные эмодзи на Samsung/Xiaomi/Huawei/AOSP рисуются разными шрифтами
 * (размер, цвет, толщина), а в альбоме и подсказке хвата важно, чтобы зверёк выглядел
 * одинаково на любом телефоне и совпадал с 3D-моделью из plush.js. Эти SVG строятся
 * из простых фигур (circle/ellipse/path) и не зависят от emoji-шрифта.
 *
 * Палитра взята из build()-описаний видов в plush.js, чтобы значок и модель были похожи.
 * Поле emoji в plush.js остаётся только для формата сохранения коллекции (id|emoji|name|total).
 */

const wrap = (inner, size) =>
  `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="${size}" height="${size}" aria-hidden="true" focusable="false">${inner}</svg>`;

const eyes = (cx = 50, cy = 52, dx = 11, r = 5) =>
  `<circle cx="${cx - dx}" cy="${cy}" r="${r}" fill="#2b2b33"/><circle cx="${cx + dx}" cy="${cy}" r="${r}" fill="#2b2b33"/>` +
  `<circle cx="${cx - dx - r * 0.35}" cy="${cy - r * 0.35}" r="${r * 0.35}" fill="#fff"/><circle cx="${cx + dx - r * 0.35}" cy="${cy - r * 0.35}" r="${r * 0.35}" fill="#fff"/>`;

const blush = (cy = 62, dx = 22, col = '#f08aa0', op = 0.45) =>
  `<ellipse cx="${50 - dx}" cy="${cy}" rx="6.5" ry="4" fill="${col}" opacity="${op}"/><ellipse cx="${50 + dx}" cy="${cy}" rx="6.5" ry="4" fill="${col}" opacity="${op}"/>`;

const FACES = {
  bunny: () =>
    `<ellipse cx="34" cy="18" rx="8" ry="22" fill="#f4efe9"/><ellipse cx="66" cy="18" rx="8" ry="22" fill="#f4efe9"/>` +
    `<ellipse cx="34" cy="20" rx="4" ry="15" fill="#f6a9ba"/><ellipse cx="66" cy="20" rx="4" ry="15" fill="#f6a9ba"/>` +
    `<circle cx="50" cy="58" r="33" fill="#f4efe9"/>` +
    `<ellipse cx="50" cy="68" rx="16" ry="12" fill="#ffffff"/>` +
    eyes(50, 52) + blush(62, 23) +
    `<path d="M46 61h8l-4 5z" fill="#e4798c"/><path d="M50 66v4M50 70q-5 5-9 1M50 70q5 5 9 1" stroke="#8a5a63" stroke-width="2" fill="none" stroke-linecap="round"/>`,

  cat: () =>
    `<path d="M20 40L24 12l22 14z" fill="#f0a055"/><path d="M80 40L76 12 54 26z" fill="#f0a055"/>` +
    `<path d="M25 34l2-14 13 9z" fill="#f6c9a0"/><path d="M75 34l-2-14-13 9z" fill="#f6c9a0"/>` +
    `<circle cx="50" cy="57" r="33" fill="#f0a055"/>` +
    `<ellipse cx="50" cy="68" rx="17" ry="12" fill="#fde6c8"/>` +
    eyes(50, 51) +
    `<path d="M45 61h10l-5 5z" fill="#c96a5a"/>` +
    `<path d="M50 66v4M50 70q-5 5-9 1M50 70q5 5 9 1" stroke="#7a5540" stroke-width="2" fill="none" stroke-linecap="round"/>` +
    `<path d="M16 56h14M16 64h14M84 56H70M84 64H70" stroke="#7a5540" stroke-width="2" stroke-linecap="round"/>`,

  dog: () =>
    `<ellipse cx="19" cy="50" rx="10" ry="22" fill="#8a6335"/><ellipse cx="81" cy="50" rx="10" ry="22" fill="#8a6335"/>` +
    `<circle cx="50" cy="56" r="32" fill="#c99a62"/>` +
    `<ellipse cx="50" cy="68" rx="16" ry="12" fill="#f3e0c3"/>` +
    eyes(50, 50) +
    `<ellipse cx="50" cy="62" rx="6" ry="4.5" fill="#3b2a20"/><path d="M50 66v4M45 72q5 4 10 0" stroke="#3b2a20" stroke-width="2" fill="none" stroke-linecap="round"/>` +
    `<path d="M34 38q8-6 16-2" stroke="#8a6335" stroke-width="3" fill="none" stroke-linecap="round"/>`,

  pig: () =>
    `<path d="M22 35L30 16l15 14z" fill="#f8aab9"/><path d="M78 35L70 16 55 30z" fill="#f8aab9"/>` +
    `<circle cx="50" cy="57" r="32" fill="#f8aab9"/>` +
    `<ellipse cx="50" cy="64" rx="15" ry="11" fill="#fbc3cd"/>` +
    `<circle cx="44" cy="64" r="3" fill="#c96a86"/><circle cx="56" cy="64" r="3" fill="#c96a86"/>` +
    eyes(50, 50, 12, 4.5) + blush(74, 0, '#f08aa0', 0) +
    `<path d="M41 76q9 6 18 0" stroke="#c96a86" stroke-width="2.4" fill="none" stroke-linecap="round"/>`,

  duck: () =>
    `<circle cx="50" cy="56" r="32" fill="#ffd83d"/>` +
    `<ellipse cx="50" cy="36" rx="16" ry="7" fill="#ffe98a"/>` +
    eyes(50, 48, 13, 5) +
    `<ellipse cx="50" cy="64" rx="14" ry="7" fill="#ff9a2e"/><path d="M36 64q14 8 28 0" stroke="#e07f1a" stroke-width="2" fill="none"/>` +
    `<circle cx="46" cy="61" r="1.8" fill="#c96a14"/><circle cx="54" cy="61" r="1.8" fill="#c96a14"/>`,

  frog: () =>
    `<circle cx="50" cy="60" r="32" fill="#6dc24b"/>` +
    `<circle cx="33" cy="32" r="13" fill="#6dc24b"/><circle cx="67" cy="32" r="13" fill="#6dc24b"/>` +
    `<circle cx="33" cy="32" r="9" fill="#ffffff"/><circle cx="67" cy="32" r="9" fill="#ffffff"/>` +
    `<circle cx="33" cy="32" r="5" fill="#2b2b33"/><circle cx="67" cy="32" r="5" fill="#2b2b33"/>` +
    `<circle cx="31" cy="30" r="1.7" fill="#fff"/><circle cx="65" cy="30" r="1.7" fill="#fff"/>` +
    `<ellipse cx="50" cy="72" rx="20" ry="11" fill="#dff5b0"/>` +
    `<path d="M30 60q20 16 40 0" stroke="#3a7a27" stroke-width="3" fill="none" stroke-linecap="round"/>` +
    blush(74, 26, '#f08aa0', 0.5),

  sheep: () =>
    `<g fill="#f6f4ee"><circle cx="31" cy="34" r="15"/><circle cx="50" cy="26" r="17"/><circle cx="69" cy="34" r="15"/><circle cx="24" cy="54" r="14"/><circle cx="76" cy="54" r="14"/><circle cx="50" cy="74" r="16"/></g>` +
    `<ellipse cx="50" cy="55" rx="25" ry="24" fill="#4a4650"/>` +
    `<ellipse cx="22" cy="50" rx="7" ry="11" fill="#4a4650"/><ellipse cx="78" cy="50" rx="7" ry="11" fill="#4a4650"/>` +
    `<circle cx="40" cy="51" r="5.5" fill="#fff"/><circle cx="60" cy="51" r="5.5" fill="#fff"/>` +
    `<circle cx="41" cy="52" r="3" fill="#1b1b20"/><circle cx="59" cy="52" r="3" fill="#1b1b20"/>` +
    `<ellipse cx="50" cy="64" rx="6" ry="4" fill="#2b2b33"/><path d="M50 68v4M45 73q5 4 10 0" stroke="#2b2b33" stroke-width="2" fill="none" stroke-linecap="round"/>`,

  chick: () =>
    `<path d="M50 14q4 8 0 14q-4-6 0-14z" fill="#f3c92a"/>` +
    `<circle cx="50" cy="56" r="31" fill="#ffe04a"/>` +
    `<ellipse cx="47" cy="44" rx="18" ry="13" fill="#fff1a0" transform="rotate(-12 47 44)"/>` +
    eyes(50, 48, 13, 5) +
    `<path d="M50 60l-8 8h16z" fill="#ff9a2e"/><path d="M42 68h16" stroke="#e07f1a" stroke-width="2" stroke-linecap="round"/>` +
    blush(66, 24, '#ff9fa0', 0.6),

  cow: () =>
    `<path d="M28 26q-8-10-2-14 6-3 10 10z" fill="#e8dcc0"/><path d="M72 26q8-10 2-14-6-3-10 10z" fill="#e8dcc0"/>` +
    `<ellipse cx="18" cy="46" rx="9" ry="8" fill="#f0e6d6"/><ellipse cx="82" cy="46" rx="9" ry="8" fill="#f0e6d6"/>` +
    `<circle cx="50" cy="57" r="32" fill="#fafafa"/>` +
    `<ellipse cx="36" cy="38" rx="10" ry="8" fill="#3a3a3f"/><ellipse cx="66" cy="44" rx="8" ry="6" fill="#3a3a3f"/>` +
    `<ellipse cx="50" cy="68" rx="17" ry="13" fill="#f6cbd8"/>` +
    eyes(50, 50, 13, 5) +
    `<circle cx="44" cy="67" r="2.5" fill="#7a4a55"/><circle cx="56" cy="67" r="2.5" fill="#7a4a55"/>` +
    `<path d="M42 75q8 4 16 0" stroke="#7a4a55" stroke-width="2" fill="none" stroke-linecap="round"/>`,

  bear: () =>
    `<circle cx="26" cy="26" r="13" fill="#a06b3f"/><circle cx="74" cy="26" r="13" fill="#a06b3f"/>` +
    `<circle cx="26" cy="26" r="7" fill="#d9a882"/><circle cx="74" cy="26" r="7" fill="#d9a882"/>` +
    `<circle cx="50" cy="58" r="32" fill="#a06b3f"/>` +
    `<ellipse cx="50" cy="68" rx="16" ry="12" fill="#e9cfa4"/>` +
    eyes(50, 52) +
    `<ellipse cx="50" cy="62" rx="5.5" ry="4" fill="#2e1e12"/><path d="M50 66v4M45 72q5 4 10 0" stroke="#2e1e12" stroke-width="2" fill="none" stroke-linecap="round"/>`,

  fox: () =>
    `<path d="M18 44L24 12l24 16z" fill="#ea7a2c"/><path d="M82 44L76 12 52 28z" fill="#ea7a2c"/>` +
    `<path d="M23 38l5-18 15 10z" fill="#3a2a22"/><path d="M77 38l-5-18-15 10z" fill="#3a2a22"/>` +
    `<circle cx="50" cy="57" r="31" fill="#ea7a2c"/>` +
    `<path d="M22 62q10 22 28 22t28-22q-14 6-28 6t-28-6z" fill="#fff4e6"/>` +
    eyes(50, 51) +
    `<ellipse cx="50" cy="68" rx="6" ry="4.5" fill="#2e1e12"/><path d="M50 72v3M45 76q5 4 10 0" stroke="#2e1e12" stroke-width="2" fill="none" stroke-linecap="round"/>`,

  monkey: () =>
    `<circle cx="18" cy="50" r="11" fill="#8a5a3a"/><circle cx="82" cy="50" r="11" fill="#8a5a3a"/>` +
    `<circle cx="18" cy="50" r="6" fill="#e8c9a0"/><circle cx="82" cy="50" r="6" fill="#e8c9a0"/>` +
    `<circle cx="50" cy="55" r="31" fill="#8a5a3a"/>` +
    `<ellipse cx="50" cy="52" rx="24" ry="20" fill="#e8c9a0"/>` +
    `<ellipse cx="50" cy="68" rx="17" ry="14" fill="#f2dcc0"/>` +
    eyes(50, 49, 10, 4.5) +
    `<circle cx="46" cy="62" r="2" fill="#70482c"/><circle cx="54" cy="62" r="2" fill="#70482c"/>` +
    `<path d="M40 70q10 7 20 0" stroke="#70482c" stroke-width="2.4" fill="none" stroke-linecap="round"/>`,

  penguin: () =>
    `<circle cx="50" cy="56" r="32" fill="#2b2f3a"/>` +
    `<ellipse cx="50" cy="60" rx="24" ry="23" fill="#f7f7f7"/>` +
    `<ellipse cx="50" cy="38" rx="18" ry="15" fill="#f7f7f7"/>` +
    eyes(50, 48, 11, 5) +
    `<path d="M50 60l-8 9h16z" fill="#ff9a2e"/><path d="M42 69h16" stroke="#e07f1a" stroke-width="2" stroke-linecap="round"/>` +
    `<ellipse cx="24" cy="70" rx="8" ry="15" fill="#232733"/><ellipse cx="76" cy="70" rx="8" ry="15" fill="#232733"/>`,

  owl: () =>
    `<path d="M18 40L22 12l16 12z" fill="#6e5338"/><path d="M82 40L78 12 62 24z" fill="#6e5338"/>` +
    `<circle cx="50" cy="56" r="32" fill="#8b6b4a"/>` +
    `<ellipse cx="50" cy="62" rx="22" ry="20" fill="#d9c09a"/>` +
    `<circle cx="38" cy="50" r="13" fill="#f3e6c8"/><circle cx="62" cy="50" r="13" fill="#f3e6c8"/>` +
    `<circle cx="38" cy="50" r="7" fill="#f2b632"/><circle cx="62" cy="50" r="7" fill="#f2b632"/>` +
    `<circle cx="38" cy="50" r="4" fill="#111"/><circle cx="62" cy="50" r="4" fill="#111"/>` +
    `<circle cx="36" cy="48" r="1.5" fill="#fff"/><circle cx="60" cy="48" r="1.5" fill="#fff"/>` +
    `<path d="M50 58l-6 8h12z" fill="#e8902a"/><path d="M38 78q12 6 24 0" stroke="#6e5338" stroke-width="2" fill="none" stroke-linecap="round"/>`,

  panda: () =>
    `<circle cx="24" cy="26" r="12" fill="#26262b"/><circle cx="76" cy="26" r="12" fill="#26262b"/>` +
    `<circle cx="50" cy="56" r="32" fill="#f8f8f8"/>` +
    `<ellipse cx="36" cy="50" rx="11" ry="13" fill="#26262b" transform="rotate(-18 36 50)"/>` +
    `<ellipse cx="64" cy="50" rx="11" ry="13" fill="#26262b" transform="rotate(18 64 50)"/>` +
    `<circle cx="37" cy="50" r="4" fill="#fff"/><circle cx="63" cy="50" r="4" fill="#fff"/>` +
    `<circle cx="37" cy="50" r="2.2" fill="#111"/><circle cx="63" cy="50" r="2.2" fill="#111"/>` +
    `<ellipse cx="50" cy="66" rx="6" ry="4.5" fill="#26262b"/><path d="M50 70v4M45 76q5 4 10 0" stroke="#26262b" stroke-width="2" fill="none" stroke-linecap="round"/>`,

  lion: () =>
    `<g fill="#c98a2e"><circle cx="50" cy="14" r="12"/><circle cx="27" cy="22" r="12"/><circle cx="73" cy="22" r="12"/><circle cx="15" cy="45" r="12"/><circle cx="85" cy="45" r="12"/><circle cx="18" cy="70" r="12"/><circle cx="82" cy="70" r="12"/><circle cx="34" cy="86" r="12"/><circle cx="66" cy="86" r="12"/><circle cx="50" cy="16" r="12"/></g>` +
    `<circle cx="50" cy="56" r="30" fill="#e9b049"/>` +
    `<ellipse cx="50" cy="68" rx="16" ry="12" fill="#f6dca0"/>` +
    eyes(50, 51) +
    `<path d="M45 62h10l-5 5z" fill="#7a4a20"/><path d="M50 67v4M45 73q5 4 10 0" stroke="#7a4a20" stroke-width="2" fill="none" stroke-linecap="round"/>`,

  elephant: () =>
    `<ellipse cx="17" cy="48" rx="14" ry="20" fill="#9fb6cb"/><ellipse cx="83" cy="48" rx="14" ry="20" fill="#9fb6cb"/>` +
    `<ellipse cx="17" cy="48" rx="9" ry="14" fill="#b9cde0"/><ellipse cx="83" cy="48" rx="9" ry="14" fill="#b9cde0"/>` +
    `<circle cx="50" cy="54" r="30" fill="#9fb6cb"/>` +
    eyes(50, 48, 12, 4.5) +
    `<path d="M50 58q2 12-3 20q-4 8 1 12q5 4 9 0" stroke="#9fb6cb" stroke-width="11" fill="none" stroke-linecap="round"/>` +
    `<path d="M50 58q2 12-3 20q-4 8 1 12q5 4 9 0" stroke="#7f96ab" stroke-width="2" fill="none" stroke-linecap="round" opacity="0.6"/>` +
    `<path d="M40 74q-4 6 0 8M60 74q4 6 0 8" stroke="#e8f2ff" stroke-width="3" fill="none" stroke-linecap="round"/>`,

  puzik: () =>
    `<path d="M36 28L32 6" stroke="#6cc027" stroke-width="4" stroke-linecap="round"/><path d="M64 28L68 6" stroke="#6cc027" stroke-width="4" stroke-linecap="round"/>` +
    `<circle cx="32" cy="6" r="5" fill="#ffd54f"/><circle cx="68" cy="6" r="5" fill="#ffd54f"/>` +
    `<ellipse cx="50" cy="57" rx="32" ry="33" fill="#7fd631"/>` +
    `<ellipse cx="50" cy="40" rx="22" ry="16" fill="#9be84a"/>` +
    `<ellipse cx="37" cy="52" rx="9" ry="11" fill="#fff"/><ellipse cx="63" cy="52" rx="9" ry="11" fill="#fff"/>` +
    `<ellipse cx="37" cy="52" rx="5.5" ry="7" fill="#2a8f8a"/><ellipse cx="63" cy="52" rx="5.5" ry="7" fill="#2a8f8a"/>` +
    `<circle cx="37" cy="52" r="3" fill="#14161c"/><circle cx="63" cy="52" r="3" fill="#14161c"/>` +
    `<circle cx="35" cy="50" r="1.4" fill="#fff"/><circle cx="61" cy="50" r="1.4" fill="#fff"/>` +
    `<path d="M41 74q9 7 18 0" stroke="#2a8f8a" stroke-width="3" fill="none" stroke-linecap="round"/>` +
    `<ellipse cx="22" cy="68" rx="6" ry="4" fill="#f08aa0" opacity="0.45"/><ellipse cx="78" cy="68" rx="6" ry="4" fill="#f08aa0" opacity="0.45"/>`,

  horse: () =>
    `<path d="M22 34L26 14l16 12z" fill="#b07a4a"/><path d="M78 34L74 14 58 26z" fill="#b07a4a"/>` +
    `<circle cx="50" cy="57" r="31" fill="#b07a4a"/>` +
    `<path d="M50 26q-16 4-18 22q8-10 18-8q10-2 18 8q-2-18-18-22z" fill="#5c3a24"/>` +
    `<ellipse cx="50" cy="70" rx="16" ry="12" fill="#e6c9a8"/>` +
    eyes(50, 50, 13, 5) +
    `<ellipse cx="45" cy="68" rx="2.5" ry="3.5" fill="#4a2e1c"/><ellipse cx="55" cy="68" rx="2.5" ry="3.5" fill="#4a2e1c"/>` +
    `<path d="M43 76q7 4 14 0" stroke="#4a2e1c" stroke-width="2" fill="none" stroke-linecap="round"/>`,

  alpaca: () =>
    `<path d="M27 34L29 12l14 14z" fill="#f2e3c9"/><path d="M73 34L71 12 57 26z" fill="#f2e3c9"/>` +
    `<g fill="#f2e3c9"><circle cx="32" cy="32" r="12"/><circle cx="50" cy="24" r="13"/><circle cx="68" cy="32" r="12"/></g>` +
    `<circle cx="50" cy="58" r="30" fill="#f2e3c9"/>` +
    `<ellipse cx="50" cy="68" rx="15" ry="12" fill="#e4cfa4"/>` +
    eyes(50, 51, 12, 4.5) +
    `<path d="M45 63h10l-5 5z" fill="#b08a5a"/><path d="M50 68v3M45 73q5 4 10 0" stroke="#b08a5a" stroke-width="2" fill="none" stroke-linecap="round"/>`,

  shiba: () =>
    `<path d="M20 42L26 12l22 14z" fill="#e8a04a"/><path d="M80 42L74 12 52 26z" fill="#e8a04a"/>` +
    `<path d="M25 36l3-15 13 9z" fill="#f7d9b0"/><path d="M75 36l-3-15-13 9z" fill="#f7d9b0"/>` +
    `<circle cx="50" cy="57" r="31" fill="#e8a04a"/>` +
    `<path d="M22 64q10 20 28 20t28-20q-14 5-28 5t-28-5z" fill="#fdf3e3"/>` +
    eyes(50, 50, 12, 4.8) +
    `<ellipse cx="50" cy="64" rx="5.5" ry="4" fill="#3a2a20"/><path d="M50 68v4M45 73q5 4 10 0" stroke="#3a2a20" stroke-width="2" fill="none" stroke-linecap="round"/>` +
    blush(58, 23, '#f08aa0', 0.35),

  husky: () =>
    `<path d="M18 40L24 10l24 16z" fill="#8c9bb0"/><path d="M82 40L76 10 52 26z" fill="#8c9bb0"/>` +
    `<path d="M23 34l4-15 15 10z" fill="#e6d6d0"/><path d="M77 34l-4-15-15 10z" fill="#e6d6d0"/>` +
    `<circle cx="50" cy="57" r="31" fill="#8c9bb0"/>` +
    `<path d="M26 40q6 20 24 20q18 0 24-20q-6 14-24 14q-18 0-24-14z" fill="#f4f1ea"/>` +
    `<path d="M28 66q6 18 22 18t22-18q-10 6-22 6t-22-6z" fill="#f4f1ea"/>` +
    `<circle cx="38" cy="50" r="5.5" fill="#fff"/><circle cx="62" cy="50" r="5.5" fill="#fff"/>` +
    `<circle cx="38" cy="50" r="3.2" fill="#3d8bd9"/><circle cx="62" cy="50" r="3.2" fill="#3d8bd9"/>` +
    `<circle cx="38" cy="50" r="1.6" fill="#1b1b20"/><circle cx="62" cy="50" r="1.6" fill="#1b1b20"/>` +
    `<ellipse cx="50" cy="64" rx="5.5" ry="4" fill="#2b2b33"/><path d="M50 68v4M45 73q5 4 10 0" stroke="#2b2b33" stroke-width="2" fill="none" stroke-linecap="round"/>`,

  deer: () =>
    `<path d="M28 30q2-14 10-20M33 22q6-10 12-10M72 30q-2-14-10-20M67 22q-6-10-12-10" stroke="#8a6a45" stroke-width="4" fill="none" stroke-linecap="round"/>` +
    `<circle cx="26" cy="36" r="7" fill="#c98a54"/><circle cx="74" cy="36" r="7" fill="#c98a54"/>` +
    `<ellipse cx="20" cy="48" rx="7" ry="11" fill="#c98a54"/><ellipse cx="80" cy="48" rx="7" ry="11" fill="#c98a54"/>` +
    `<circle cx="50" cy="58" r="30" fill="#c98a54"/>` +
    `<circle cx="34" cy="40" r="4" fill="#f4dcb8"/><circle cx="64" cy="40" r="4" fill="#f4dcb8"/><circle cx="62" cy="78" r="4" fill="#f4dcb8"/>` +
    `<ellipse cx="50" cy="68" rx="16" ry="12" fill="#f6e0c4"/>` +
    eyes(50, 52, 12, 4.8) +
    `<ellipse cx="50" cy="64" rx="5.5" ry="4" fill="#3a2a20"/><path d="M50 68v4M45 73q5 4 10 0" stroke="#3a2a20" stroke-width="2" fill="none" stroke-linecap="round"/>`,

  unicorn: () =>
    `<path d="M44 26L50 4l6 22z" fill="#ffd04a"/><path d="M50 8v14" stroke="#e0a800" stroke-width="2"/>` +
    `<g><circle cx="26" cy="34" r="8" fill="#ff6b9d"/><circle cx="36" cy="24" r="8" fill="#ffb84d"/><circle cx="50" cy="20" r="8" fill="#4dc3ff"/><circle cx="64" cy="24" r="8" fill="#8ad46b"/><circle cx="74" cy="34" r="8" fill="#b07be8"/></g>` +
    `<circle cx="50" cy="58" r="30" fill="#ffffff"/>` +
    `<ellipse cx="50" cy="68" rx="15" ry="12" fill="#fdf3ff"/>` +
    eyes(50, 51, 12, 5) +
    `<ellipse cx="50" cy="64" rx="5" ry="3.8" fill="#e4798c"/><path d="M50 68v3M45 73q5 4 10 0" stroke="#b06a75" stroke-width="2" fill="none" stroke-linecap="round"/>` +
    blush(62, 23),
};

/** Значок зверька по id вида из plush.js. Неизвестный id — нейтральная мордочка. */
export function plushIcon(id, size = 40) {
  const face = FACES[id];
  if (face) return wrap(face(), size);
  return wrap(
    `<circle cx="50" cy="56" r="30" fill="#cfd8dc"/>` + eyes(50, 52, 11, 5) +
    `<path d="M41 68q9 7 18 0" stroke="#607d8b" stroke-width="3" fill="none" stroke-linecap="round"/>`,
    size
  );
}

/** Замок для ещё не выигранных ячеек альбома. */
export function lockIcon(size = 36) {
  return wrap(
    `<rect x="28" y="42" width="44" height="36" rx="9" fill="#b0bec5"/>` +
    `<path d="M36 42V32a14 14 0 0 1 28 0v10" stroke="#78909c" stroke-width="7" fill="none" stroke-linecap="round"/>` +
    `<circle cx="50" cy="56" r="6" fill="#607d8b"/><path d="M50 60v9" stroke="#607d8b" stroke-width="5" stroke-linecap="round"/>`,
    size
  );
}

/** Плюшевый медвежонок для кнопки «Мои зверята» в HUD. */
export function teddyIcon(size = 20) {
  return wrap(
    `<circle cx="26" cy="26" r="13" fill="#a06b3f"/><circle cx="74" cy="26" r="13" fill="#a06b3f"/>` +
    `<circle cx="26" cy="26" r="7" fill="#d9a882"/><circle cx="74" cy="26" r="7" fill="#d9a882"/>` +
    `<circle cx="50" cy="58" r="32" fill="#a06b3f"/>` +
    `<ellipse cx="50" cy="68" rx="16" ry="12" fill="#e9cfa4"/>` +
    eyes(50, 52, 11, 5) +
    `<ellipse cx="50" cy="62" rx="5.5" ry="4" fill="#2e1e12"/><path d="M50 66v4M45 72q5 4 10 0" stroke="#2e1e12" stroke-width="2" fill="none" stroke-linecap="round"/>`,
    size
  );
}
