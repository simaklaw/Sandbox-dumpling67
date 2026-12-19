// Генератор лабиринта (recursive backtracker) для G31. Возвращает сетку стен.
export function generateMaze(cols = 11, rows = 17, seed = 1) {
  let s = seed; const rnd = () => ((s = (s * 1664525 + 1013904223) >>> 0) / 4294967296);
  const W = cols * 2 + 1, H = rows * 2 + 1;
  const g = Array.from({ length: H }, () => Array(W).fill(1));
  const stack: [number, number][] = [[1, 1]]; g[1][1] = 0;
  while (stack.length) {
    const [x, y] = stack[stack.length - 1];
    const dirs = [[2, 0], [-2, 0], [0, 2], [0, -2]].sort(() => rnd() - 0.5)
      .filter(([dx, dy]) => x + dx > 0 && x + dx < W && y + dy > 0 && y + dy < H && g[y + dy][x + dx] === 1);
    if (!dirs.length) { stack.pop(); continue; }
    const [dx, dy] = dirs[0]; g[y + dy / 2][x + dx / 2] = 0; g[y + dy][x + dx] = 0; stack.push([x + dx, y + dy]);
  }
  return g; // 1 = стена (кусты/камни), 0 = дорожка; старт [1,1], сундук в дальнем углу
}
