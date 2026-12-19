export type Confidence = 'high' | 'medium' | 'guess';
export interface GameDef {
  id: string; title_ru: string; category: string; order: number;
  confidence: Confidence; sticker: string; status: 'todo' | 'wip' | 'done';
}
export interface HubLayout {
  columns: number; card_width_pct: number; gap: number; stagger_offset_pct: number;
  idle_wobble_deg: number; idle_wobble_period_s: [number, number];
}
