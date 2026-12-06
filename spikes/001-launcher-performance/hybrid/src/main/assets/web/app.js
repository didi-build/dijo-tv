"use strict";
// Prototype H: screen build + D-pad navigation. Focus is a CSS class (no browser focus/scroll),
// rows slide with GPU transforms, and each row remembers its column (like Google TV).

const $ = (sel, el = document) => el.querySelector(sel);
const rowsEl = $("#rows");
const rows = [];        // [{ el, track, cards: [el], col }]
let r = 0;

function card(html, cls, onEnter) {
  const el = document.createElement("div");
  el.className = "card " + (cls || "");
  el.innerHTML = html;
  el._enter = onEnter || (() => {});
  return el;
}

function addRow(title, cards) {
  const el = document.createElement("section");
  el.className = "row";
  el.innerHTML = `<h2>${title}</h2><div class="viewport"><div class="track"></div></div>`;
  const track = $(".track", el);
  cards.forEach(c => track.appendChild(c));
  rowsEl.appendChild(el);
  rows.push({ el, track, cards, col: 0, x: 0 });
}

function build() {
  let apps = [];
  try { apps = JSON.parse(window.Bridge ? Bridge.apps() : "[]"); } catch (e) { apps = []; }
  addRow("Apps", apps.map(a =>
    card(`<img src="/icon/${encodeURIComponent(a.pkg)}.png" alt=""><div class="label">${a.label}</div>`,
      "", () => window.Bridge && Bridge.launch(a.pkg))));
  addRow("Inputs", [
    card(`<div class="name">Laptop</div><div class="sub">HDMI 1</div>`, "tile c-laptop"),
    card(`<div class="name">PlayStation</div><div class="sub">HDMI 3</div>`, "tile c-ps"),
    card(`<div class="name">Games</div><div class="sub">Dijo Games</div>`, "tile c-games"),
  ]);
  const scroll = [];
  for (let i = 1; i <= 30; i++) {
    const h = (i * 37) % 360;
    scroll.push(card(`<div class="num">${i}</div>`));
    scroll[i - 1].style.background = `linear-gradient(135deg, hsl(${h} 60% 45%), hsl(${(h + 40) % 360} 60% 28%))`;
  }
  addRow("Scroll test", scroll);
  focus();
}

function focus() {
  document.querySelectorAll(".card.focus").forEach(c => c.classList.remove("focus"));
  const row = rows[r];
  if (!row || !row.cards.length) return;
  const c = row.cards[row.col];
  c.classList.add("focus");

  // Horizontal: keep the focused card inside the row with a fixed left pivot.
  const cardW = c.offsetWidth, gap = parseFloat(getComputedStyle(row.track).columnGap) || 0;
  const viewW = row.el.clientWidth - parseFloat(getComputedStyle(row.el).paddingLeft) * 2;
  const left = row.col * (cardW + gap);
  const maxX = Math.max(0, row.track.scrollWidth - viewW);
  const pivot = cardW + gap; // one card of context to the left once scrolling starts
  row.x = Math.min(maxX, Math.max(0, left - pivot));
  row.track.style.transform = `translateX(${-row.x}px)`;

  // Vertical: bring the focused row up when it would sit too low.
  const y = Math.max(0, row.el.offsetTop + row.el.offsetHeight - (window.innerHeight - rowsEl.offsetTop) + 20);
  rowsEl.style.transform = `translateY(${-y}px)`;
}

function move(dr, dc) {
  if (dr) {
    const nr = r + dr;
    if (nr < 0 || nr >= rows.length || !rows[nr].cards.length) return;
    r = nr;
  } else {
    const row = rows[r];
    const nc = row.col + dc;
    if (nc < 0 || nc >= row.cards.length) return;
    row.col = nc;
  }
  focus();
}

document.addEventListener("keydown", e => {
  switch (e.key) {
    case "ArrowRight": move(0, 1); break;
    case "ArrowLeft": move(0, -1); break;
    case "ArrowDown": move(1, 0); break;
    case "ArrowUp": move(-1, 0); break;
    case "Enter": rows[r]?.cards[rows[r].col]?._enter(); break;
    default: return;
  }
  e.preventDefault();
});

const DAYS = ["Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"];
const MONTHS = ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"];
let lastMinute = -1;
function tick() {
  const d = new Date();
  if (d.getMinutes() === lastMinute) return;
  lastMinute = d.getMinutes();
  const h = d.getHours() % 12 || 12;
  $("#time").textContent = `${h}:${String(d.getMinutes()).padStart(2, "0")}`;
  $("#date").textContent = `${DAYS[d.getDay()]}, ${MONTHS[d.getMonth()]} ${d.getDate()}`;
}

tick();
setInterval(tick, 1000);
build();

// Report "ready" once every card image is decoded and two frames have been produced.
const bgImg = new Image();
bgImg.src = "bg.jpg";
Promise.all([bgImg, ...document.images].map(img => img.decode().catch(() => {})))
  .then(() => requestAnimationFrame(() => requestAnimationFrame(() => window.Bridge && Bridge.ready())));
