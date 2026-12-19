// Подключение токенов: цвета — это CSS-переменные из tokens.css (bg-surface, text-muted и т.п.)
/** @type {import('tailwindcss').Config} */
module.exports = {
  content: ['./index.html', './src/**/*.{ts,tsx,html}'],
  theme: {
    extend: {
      colors: Object.fromEntries(
        ['bg','surface','surface-raised','border','border-input','text','text-muted','accent','on-accent','action','on-action','info','on-info','hype','on-hype','danger','on-danger','success','locked']
          .map((k) => [k, `var(--color-${k})`])
      ),
      fontFamily: { display: 'var(--font-display)', sans: 'var(--font-sans)', mono: 'var(--font-mono)' },
      borderRadius: { sm: 'var(--radius-sm)', md: 'var(--radius-md)', lg: 'var(--radius-lg)', pill: 'var(--radius-pill)' },
      boxShadow: { card: 'var(--shadow-card)', pop: 'var(--shadow-pop)', button: 'var(--shadow-button)' },
      transitionTimingFunction: { bounce: 'var(--motion-bounce)', soft: 'var(--motion-ease)' },
    },
  },
};
