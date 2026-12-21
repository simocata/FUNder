// Gli omini tra cui scegliere quando non si vuole mettere una foto. Sono disegni semplici fatti qui:
// stessa testa e spalle, cambiano i colori e un particolare (capelli, occhiali, barba…).
const PELLE = '#ffd9b8'
const SCURO = '#2a1638'

function disegno(sfondo, maglia, dietro, davanti) {
  return `<svg xmlns="http://www.w3.org/2000/svg" width="400" height="400" viewBox="0 0 100 100">
<rect width="100" height="100" fill="${sfondo}"/>${dietro}
<path d="M18 100c2-22 16-30 32-30s30 8 32 30z" fill="${maglia}"/>
<circle cx="50" cy="44" r="22" fill="${PELLE}"/>
<circle cx="42" cy="44" r="2.6" fill="${SCURO}"/><circle cx="58" cy="44" r="2.6" fill="${SCURO}"/>
<path d="M42 53q8 7 16 0" fill="none" stroke="${SCURO}" stroke-width="2.6" stroke-linecap="round"/>${davanti}
</svg>`
}

const capelli = (colore) => `<path d="M28 44c-1-18 9-26 22-26s23 8 22 26c-5-9-10-13-14-14-8 6-19 7-30 14z" fill="${colore}"/>`

export const OMINI = [
  { nome: 'Semplice', svg: disegno('#ff8fa3', '#2a1638', '', '') },
  { nome: 'Capelli corti', svg: disegno('#7fd1c7', '#2a1638', '', capelli('#4a2c1d')) },
  { nome: 'Capelli lunghi', svg: disegno('#ffc857', '#6c3fc4', '<path d="M24 74V42c0-17 11-26 26-26s26 9 26 26v32z" fill="#7a3b1d"/>', capelli('#7a3b1d')) },
  {
    nome: 'Occhiali',
    svg: disegno('#8fb8ff', '#ff4d6d', '', `${capelli('#2a1638')}<g fill="none" stroke="#2a1638" stroke-width="2.4"><circle cx="42" cy="44" r="7"/><circle cx="58" cy="44" r="7"/><path d="M49 43h2"/></g>`),
  },
  { nome: 'Cappellino', svg: disegno('#b79cff', '#2a1638', '', '<path d="M29 34c1-12 10-18 21-18s20 6 21 18z" fill="#ff4d6d"/><path d="M60 30h22c1 5-1 6-4 6H60z" fill="#ff4d6d"/>') },
  {
    nome: 'Barba',
    svg: disegno('#9fd67a', '#1f4d8a', '', `${capelli('#2a1638')}<path d="M29 48c2 14 11 22 21 22s19-8 21-22c-6 6-10 4-13 2q-8-3-16 0c-3 2-7 4-13-2z" fill="#2a1638"/><path d="M43 55q7 5 14 0" fill="none" stroke="#fff" stroke-width="2.4" stroke-linecap="round"/>`),
  },
  { nome: 'Riccio', svg: disegno('#ff9f6e', '#146c63', '<g fill="#2a1638"><circle cx="30" cy="36" r="11"/><circle cx="38" cy="24" r="12"/><circle cx="52" cy="20" r="12"/><circle cx="65" cy="26" r="12"/><circle cx="71" cy="39" r="10"/></g>', '') },
  { nome: 'Chignon', svg: disegno('#f4a7e0', '#3d2a6b', '<circle cx="50" cy="17" r="10" fill="#c2571a"/>', capelli('#c2571a')) },
]

export const comeImmagine = (svg) => `data:image/svg+xml,${encodeURIComponent(svg)}`
