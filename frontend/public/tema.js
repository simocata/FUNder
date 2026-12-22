// Il tema scelto va messo prima di disegnare la pagina (vedi InterruttoreTema)
try {
  if (localStorage.getItem('tema') === 'chiaro') document.documentElement.dataset.tema = 'chiaro'
} catch {
  // memoria del browser bloccata: resta il tema scuro
}
