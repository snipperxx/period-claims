"use strict";

const $ = id => document.getElementById(id);
const sections = ["search", "place", "sources"];
let sourcesById = {};
let page = 0;
let visit = 0;
let redraw = () => {};

async function get(path, parameters = {}) {
  const query = new URLSearchParams(Object.entries(parameters).filter(([, value]) => value !== ""));
  const response = await fetch(`api/${path}?${query}`);
  if (!response.ok) {
    const problem = await response.json().catch(() => ({}));
    throw new Error(problem.detail || `The server answered ${response.status}`);
  }
  return response.json();
}

function element(tag, properties = {}, ...children) {
  const node = Object.assign(document.createElement(tag), properties);
  node.append(...children);
  return node;
}

const days = value => `${Number(value.toPrecision(8))} d`;
const degrees = value => value.toFixed(5);
const coneLink = (ra, dec, radius) => `#at/${ra}/${dec}/${radius}`;

function head(...names) {
  return element("tr", {}, ...names.map(name => element("th", { scope: "col", textContent: name })));
}

function periodList(periods, onPick) {
  const items = Object.entries(periods).map(([method, value]) => {
    const text = `${days(value)} `;
    const label = element("span", { className: "muted", textContent: method });
    const shown = onPick
      ? element("button", { type: "button", textContent: text, title: "Fold the light curve", onclick: () => onPick(value) })
      : text;
    return element("li", {}, shown, " ", label);
  });
  return items.length ? element("ul", { className: "periods" }, ...items) : element("span", { className: "muted", textContent: "none" });
}

async function search() {
  const own = ++visit;
  const result = await get("rows", { ...Object.fromEntries(new FormData($("filter"))), page });
  if (own !== visit) return;
  const last = Math.max(0, Math.ceil(result.total / result.pageSize) - 1);
  $("total").textContent = result.total
    ? `${result.total.toLocaleString("en")} catalogue lines, page ${page + 1} of ${last + 1}`
    : "No catalogue line matches.";
  $("previous").disabled = page === 0;
  $("next").disabled = page >= last;
  $("rows").replaceChildren(head("Object", "Source", "Type in the source", "RA °", "Dec °", "Published periods"),
    ...result.rows.map(row => element("tr", {},
      element("td", {}, element("a", { href: coneLink(row.ra, row.dec, 3), textContent: row.objectName })),
      element("td", { textContent: sourcesById[row.sourceId].label }),
      element("td", { textContent: row.type ?? "–" }),
      element("td", { className: "number", textContent: degrees(row.ra) }),
      element("td", { className: "number", textContent: degrees(row.dec) }),
      element("td", { className: "number" }, periodList(row.periods)))));
}

async function showPlace(ra, dec, radius) {
  const own = ++visit;
  const found = await get("cone", { ra, dec, radius });
  const curves = await Promise.all(found.lightCurves.map(curve => get(`light-curves/${curve.id}`)));
  if (own !== visit) return;
  const period = element("input", { id: "period", type: "number", min: "0.001", step: "any", ariaLabel: "Period in days" });
  const canvas = element("canvas", { role: "img", ariaLabel: "Light curve folded with the chosen period" });
  const draw = () => drawFolded(canvas, curves, Number(period.value));
  const pick = value => { period.value = Number(value.toPrecision(10)); draw(); };
  period.oninput = draw;
  redraw = draw;

  const table = element("table", {}, head("Distance", "Object", "Source", "Type in the source", "Published periods", "Original line"),
    ...found.rows.map(({ distanceArcsec, row }) => {
      const raw = element("pre");
      const details = element("details", {}, element("summary", { textContent: `line ${row.lineNumber}` }), raw);
      details.ontoggle = async () => {
        if (details.open && !raw.textContent) raw.textContent = (await get(`rows/${row.id}`)).raw;
      };
      return element("tr", {},
        element("td", { className: "number", textContent: `${distanceArcsec.toFixed(2)}″` }),
        element("td", { textContent: row.objectName }),
        element("td", { textContent: sourcesById[row.sourceId].label }),
        element("td", { textContent: row.type ?? "–" }),
        element("td", { className: "number" }, periodList(row.periods, curves.length ? pick : null)),
        element("td", {}, details));
    }));
  $("place").replaceChildren(
    element("h2", { textContent: `Within ${radius}″ of RA ${degrees(Number(ra))}°, Dec ${degrees(Number(dec))}°` }),
    element("p", { className: "muted", textContent: `${found.rows.length} catalogue lines. Lines close together can still belong to different stars.` }),
    element("div", { className: "scroll" }, table));
  if (curves.length) {
    const bands = [...new Set(curves.map(curve => curve.band))].sort();
    $("place").append(element("h2", { textContent: "Light curve" }),
      element("p", {}, element("label", {}, "Period ", period, " days"), " ",
        ...bands.map(band => {
          const key = element("span", { className: "key", textContent: `${band} filter` });
          key.style.setProperty("--c", `var(--${band})`);
          return key;
        })),
      canvas);
    const first = found.rows.flatMap(({ row }) => Object.values(row.periods))[0];
    pick(first ?? 1);
  } else {
    $("place").append(element("p", { className: "muted", textContent: "There is no light curve for this position in the data directory." }));
  }
}

/** Brightness against phase, two cycles. Each filter is shown relative to its own median. */
function drawFolded(canvas, curves, period) {
  const scale = devicePixelRatio;
  const width = canvas.width = canvas.clientWidth * scale;
  const height = canvas.height = canvas.clientHeight * scale;
  const context = canvas.getContext("2d");
  const style = getComputedStyle(canvas);
  if (!(period > 0)) return;
  const sets = curves.map(curve => {
    const sorted = curve.points.map(point => point.mag).sort((a, b) => a - b);
    return { band: curve.band, points: curve.points, median: sorted[sorted.length >> 1],
      low: sorted[Math.floor(sorted.length * 0.005)], high: sorted[Math.ceil(sorted.length * 0.995) - 1] };
  });
  const top = Math.min(...sets.map(set => set.low - set.median)) - 0.05;
  const bottom = Math.max(...sets.map(set => set.high - set.median)) + 0.05;
  const left = 56 * scale, base = height - 36 * scale, right = width - 12 * scale, start = 12 * scale;
  const x = phase => left + phase / 2 * (right - left);
  const y = value => start + (value - top) / (bottom - top) * (base - start);
  context.font = `${12 * scale}px system-ui`;
  context.fillStyle = style.getPropertyValue("--muted");
  context.strokeStyle = style.getPropertyValue("--line");
  context.textAlign = "center";
  for (const phase of [0, 0.5, 1, 1.5, 2]) {
    context.fillText(phase, Math.min(x(phase), width - 14 * scale), base + 16 * scale);
    context.beginPath(); context.moveTo(x(phase), start); context.lineTo(x(phase), base); context.stroke();
  }
  context.fillText("phase", (left + right) / 2, height - 5 * scale);
  context.textAlign = "right";
  const step = [0.02, 0.05, 0.1, 0.2, 0.5, 1, 2].find(s => (bottom - top) / s <= 8) ?? 5;
  for (let value = Math.ceil(top / step) * step; value <= bottom; value += step) {
    context.fillText(value.toFixed(2).replace("-0.00", "0.00"), left - 6 * scale, y(value) + 4 * scale);
  }
  context.globalAlpha = 0.45;
  for (const set of sets) {
    context.fillStyle = style.getPropertyValue(`--${set.band}`);
    for (const point of set.points) {
      const value = point.mag - set.median;
      if (value < top || value > bottom) continue;
      const phase = point.hmjd / period % 1;
      for (const cycle of [0, 1]) context.fillRect(x(phase + cycle) - scale, y(value) - scale, 2 * scale, 2 * scale);
    }
  }
  context.globalAlpha = 1;
}

function showSources() {
  visit++;
  $("sources").replaceChildren(element("h2", { textContent: "Sources" }),
    element("div", { className: "scroll" }, element("table", {}, head("Source", "Title", "Reference", "Licence", "Lines", "SHA-256"),
      ...Object.values(sourcesById).map(source => element("tr", {},
        element("td", { textContent: source.label }),
        element("td", {}, element("a", { href: source.url, textContent: source.title })),
        element("td", { textContent: source.citation }),
        element("td", { textContent: source.license }),
        element("td", { className: "number", textContent: source.rows.toLocaleString("en") }),
        element("td", { className: "number", textContent: source.sha256.slice(0, 12), title: source.sha256 }))))));
}

function showError(error) {
  $("total").textContent = "";
  const box = element("p", { className: "error", textContent: error.message });
  box.setAttribute("role", "alert");
  document.querySelector("main > .error")?.remove();
  document.querySelector("main").prepend(box);
}

async function route() {
  const [name, ...values] = location.hash.slice(1).split("/");
  const section = name === "at" ? "place" : name === "sources" ? "sources" : "search";
  document.querySelector("main > .error")?.remove();
  if (section === "place") $("place").replaceChildren();
  for (const id of sections) $(id).hidden = id !== section;
  try {
    if (section === "place") await showPlace(...values);
    else if (section === "sources") showSources();
    else await search();
  } catch (error) {
    showError(error);
  }
}

$("filter").onsubmit = event => { event.preventDefault(); page = 0; route(); };
$("previous").onclick = () => { page--; route(); };
$("next").onclick = () => { page++; route(); };
$("cone").onsubmit = event => {
  event.preventDefault();
  const { ra, dec, radius } = Object.fromEntries(new FormData(event.target));
  location.hash = coneLink(ra, dec, radius);
};
window.addEventListener("hashchange", route);
window.addEventListener("resize", () => { if (!$("place").hidden) redraw(); });
matchMedia("(prefers-color-scheme: dark)").addEventListener("change", () => redraw());

(async () => {
  try {
    const [sources, types] = await Promise.all([get("sources"), get("types")]);
    sourcesById = Object.fromEntries(sources.map(source => [source.id, source]));
    const form = $("filter").elements;
    form.source.append(...sources.map(source => new Option(source.label, source.id)));
    form.type.append(...types.map(type => new Option(type)));
    route();
  } catch (error) {
    showError(error);
  }
})();
