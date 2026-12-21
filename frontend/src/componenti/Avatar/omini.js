// Gli avatar tra cui scegliere quando non si vuole mettere una foto. Disegnati qui, in stile piatto e senza volto:
// si combinano sfondo, maglietta, carnagione e capelli. Sul petto c'è il nome del sito.
const CHIARA = ['#f7c8b4', '#e9a58c'] // pelle e ombra sotto il mento
const ROSATA = ['#f0ad98', '#db8d78']
const AMBRA = ['#b4662f', '#96501f']
const SCURA = ['#8a4a2a', '#703a1f']

const NERO = '#14101a'
const CASTANO = '#3d231a'
const BIONDO = '#f4cb6b'
const RAME = '#98432f'
const ROSSO = '#e2582c'
const VIOLA = '#5b2fd6'

// Ogni acconciatura ha una parte dietro la testa e una davanti
const CAPELLI = {
  corti: (c) => ['', `<path d="M33 40c-3-17 7-24 19-23 9-3 18 3 16 11 0 5-1 9-1 12l-3-10c-9 2-19 0-25-3-3 3-4 8-6 13z" fill="${c}"/>`],
  ciuffo: (c) => ['', `<path d="M33 40c-4-14 2-22 12-24 6-6 18-6 27 0-5 0-6 3-5 7 3 6 1 12 0 17l-3-11c-9 0-18-2-23-6-4 4-6 10-8 17z" fill="${c}"/>`],
  cresta: (c) => ['', `<path d="M34 38c-2-10 2-17 9-19l3-7 4 5 5-6 3 7 7-3-1 8c4 4 4 9 2 15l-3-9c-9 1-18 0-23-3-3 3-4 7-6 12z" fill="${c}"/>`],
  rasati: (c) => ['', `<path d="M34 36c-1-14 6-19 16-19s17 5 16 19c-3-7-6-9-8-10-5 2-11 2-16 0-3 1-6 4-8 10z" fill="${c}"/>`],
  lunghi: (c) => [
    `<path d="M29 74c-3-10-1-20 1-32 1-18 9-27 20-27s19 9 20 27c2 12 4 22 1 32-6 3-12 0-12 0H41s-6 3-12 0z" fill="${c}"/>`,
    `<path d="M33 42c-2-16 6-25 17-25s19 9 17 25c-4-8-6-13-7-16-7 8-17 11-27 16z" fill="${c}"/>`,
  ],
  caschetto: (c) => [
    `<path d="M30 58c-2-7 0-12 0-20 1-15 9-22 20-22s19 7 20 22c0 8 2 13 0 20-5 2-10 1-10 1H40s-5 1-10-1z" fill="${c}"/>`,
    `<path d="M33 40c-1-15 7-22 17-22s18 7 17 22c-6-3-10-9-11-13-5 7-13 11-23 13z" fill="${c}"/>`,
  ],
  coda: (c) => [
    `<path d="M62 24c13 2 17 15 13 28-2 7 0 10 3 13-10 1-16-7-14-17z" fill="${c}"/>`,
    `<path d="M33 40c-2-15 6-23 17-23s19 8 17 23c-4-7-6-11-8-14-7 6-17 8-26 14z" fill="${c}"/>`,
  ],
  chignon: (c) => [
    `<circle cx="50" cy="14" r="9" fill="${c}"/>`,
    `<path d="M33 40c-2-15 6-23 17-23s19 8 17 23c-3-8-6-13-8-14-6 3-12 3-18 0-3 2-6 6-8 14z" fill="${c}"/>`,
  ],
  riccio: (c) => [
    `<g fill="${c}"><circle cx="33" cy="33" r="11"/><circle cx="39" cy="22" r="11"/><circle cx="51" cy="18" r="12"/><circle cx="62" cy="23" r="11"/><circle cx="68" cy="34" r="10"/><circle cx="30" cy="45" r="8"/><circle cx="70" cy="45" r="8"/></g>`,
    `<path d="M34 36c1-9 8-13 16-13s15 4 16 13c-5-3-7-6-9-7-4 2-10 2-14 0-2 1-5 4-9 7z" fill="${c}"/>`,
  ],
}

const OCCHIALI = `<g fill="none" stroke="#2a1638" stroke-width="1.8"><circle cx="42" cy="40" r="6.5"/><circle cx="58" cy="40" r="6.5"/><path d="M48.500 39h3"/></g>`
const barba = (c) => `<path d="M34 41c1 17 8 23 16 23s15-6 16-23c-4 9-9 8-11 7q-5-2-10 0c-2 1-7 2-11-7z" fill="${c}"/>`

function disegno({ sfondo, maglia, pelle = CHIARA, capelli, colore = NERO, occhiali, conBarba }) {
  const [dietro, davanti] = capelli ? CAPELLI[capelli](colore) : ['', '']
  const scritta = maglia === '#ffffff' ? '#2a1638' : '#ffffff'
  return `<svg xmlns="http://www.w3.org/2000/svg" width="400" height="400" viewBox="0 0 100 100">
<rect width="100" height="100" fill="${sfondo}"/>${dietro}
<path d="M14 100c1-21 12-28 27-31h18c15 3 26 10 27 31z" fill="${maglia}"/>
<path d="M43 54h14v16q-7 7-14 0z" fill="${pelle[0]}"/><path d="M43 57q7 8 14 0v6q-7 6-14 0z" fill="${pelle[1]}"/>
<circle cx="34" cy="42" r="4" fill="${pelle[0]}"/><circle cx="66" cy="42" r="4" fill="${pelle[0]}"/>
<path d="M34 37c0-12 7-18 16-18s16 6 16 18v5c0 12-8 20-16 20s-16-8-16-20z" fill="${pelle[0]}"/>
${conBarba ? barba(colore) : ''}${davanti}${occhiali ? OCCHIALI : ''}
<text x="50" y="87" text-anchor="middle" font-family="Arial, sans-serif" font-size="9" font-weight="bold" fill="${scritta}">FUNder<tspan fill="#ff4d6d">.</tspan></text>
</svg>`
}

// La sagoma senza volto: è quello che si vede finché non si sceglie altro
const SAGOMA = `<svg xmlns="http://www.w3.org/2000/svg" width="400" height="400" viewBox="0 0 100 100">
<rect width="100" height="100" fill="#6c3fc4"/>
<path d="M16 100c1-22 14-30 34-30s33 8 34 30z" fill="#f3effa"/>
<ellipse cx="50" cy="40" rx="18" ry="23" fill="#f3effa"/>
<text x="50" y="88" text-anchor="middle" font-family="Arial, sans-serif" font-size="9" font-weight="bold" fill="#2a1638">FUNder<tspan fill="#ff4d6d">.</tspan></text>
</svg>`

const SCELTE = [
  ['Capelli corti neri', { sfondo: '#4f93f7', maglia: '#ffffff', capelli: 'ciuffo' }],
  ['Capelli corti, pelle ambrata', { sfondo: '#4f93f7', maglia: '#ffffff', pelle: AMBRA, capelli: 'ciuffo' }],
  ['Ciuffo biondo', { sfondo: '#14285c', maglia: '#ffffff', capelli: 'ciuffo', colore: BIONDO }],
  ['Capelli ramati', { sfondo: '#d9b48c', maglia: '#ffffff', pelle: ROSATA, capelli: 'corti', colore: RAME }],
  ['Capelli lunghi biondi', { sfondo: '#f4a066', maglia: '#22618f', capelli: 'lunghi', colore: BIONDO }],
  ['Capelli lunghi neri', { sfondo: '#f4a066', maglia: '#22618f', capelli: 'lunghi' }],
  ['Capelli lunghi neri, pelle scura', { sfondo: '#96442f', maglia: '#22618f', pelle: AMBRA, capelli: 'lunghi' }],
  ['Capelli lunghi ramati', { sfondo: '#f4a066', maglia: '#22618f', capelli: 'lunghi', colore: RAME }],
  ['Barba', { sfondo: '#5379bd', maglia: '#17131c', pelle: ROSATA, capelli: 'corti', colore: CASTANO, conBarba: true }],
  ['Caschetto con occhiali', { sfondo: '#7d93e0', maglia: '#ffffff', capelli: 'caschetto', colore: '#46307d', occhiali: true }],
  ['Occhiali', { sfondo: '#e8edf5', maglia: '#ef6a6a', pelle: ROSATA, capelli: 'corti', colore: '#4a1430', occhiali: true }],
  ['Coda bionda', { sfondo: '#86d0cb', maglia: '#ffffff', capelli: 'coda', colore: BIONDO }],
  ['Coda ramata', { sfondo: '#86d0cb', maglia: '#ffffff', capelli: 'coda', colore: RAME }],
  ['Coda nera, pelle scura', { sfondo: '#33808c', maglia: '#ffffff', pelle: AMBRA, capelli: 'coda' }],
  ['Rasati', { sfondo: '#ecc53c', maglia: '#ffffff', pelle: AMBRA, capelli: 'rasati', colore: CASTANO }],
  ['Riccio', { sfondo: '#ecc53c', maglia: '#146c63', pelle: SCURA, capelli: 'riccio' }],
  ['Chignon', { sfondo: '#f4a7e0', maglia: '#3d2a6b', capelli: 'chignon', colore: CASTANO }],
  ['Cresta arancione', { sfondo: '#e86bbb', maglia: '#ffffff', capelli: 'cresta', colore: ROSSO }],
  ['Cresta viola', { sfondo: '#e07272', maglia: '#ffffff', capelli: 'cresta', colore: VIOLA }],
]

export const OMINI = [{ nome: 'Sagoma', svg: SAGOMA }, ...SCELTE.map(([nome, parti]) => ({ nome, svg: disegno(parti) }))]

export const comeImmagine = (svg) => `data:image/svg+xml,${encodeURIComponent(svg)}`
