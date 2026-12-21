/* DayWise — web version. Data lives in localStorage (the web twin of the Android Room DB). */
(() => {
  'use strict';

  // ---------- helpers ----------
  const $ = (s, el = document) => el.querySelector(s);
  const $$ = (s, el = document) => [...el.querySelectorAll(s)];
  const icon = (name) => window.ICONS[name] || '';
  const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const fmt = (n) => String(Math.round(n || 0)).replace(/\B(?=(\d{3})+(?!\d))/g, ' ');
  const som = (n) => `${fmt(n)} so'm`;
  const parseAmount = (s) => { const d = String(s).replace(/\D/g, ''); return d ? parseInt(d, 10) : NaN; };
  const pad = (n) => String(n).padStart(2, '0');
  const dayKey = (d = new Date()) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
  const fromKey = (k) => { const [y, m, d] = k.split('-').map(Number); return new Date(y, m - 1, d); };
  const addDays = (k, n) => { const d = fromKey(k); d.setDate(d.getDate() + n); return dayKey(d); };
  const MONTHS = ['yanvar', 'fevral', 'mart', 'aprel', 'may', 'iyun', 'iyul', 'avgust', 'sentabr', 'oktabr', 'noyabr', 'dekabr'];
  const WEEK = ['yakshanba', 'dushanba', 'seshanba', 'chorshanba', 'payshanba', 'juma', 'shanba'];
  const WEEK_SHORT = ['Ya', 'Du', 'Se', 'Ch', 'Pa', 'Ju', 'Sh'];
  const niceDate = (k) => {
    const t = dayKey();
    if (k === t) return 'Bugun';
    if (k === addDays(t, 1)) return 'Ertaga';
    if (k === addDays(t, -1)) return 'Kecha';
    const d = fromKey(k); return `${d.getDate()}-${MONTHS[d.getMonth()]}`;
  };
  const short = (n) => (n >= 1e6 ? `${(n / 1e6).toFixed(1).replace('.0', '')} mln` : fmt(n));
  const pct = (part, total) => { const p = (part / total) * 100; return p > 0 && p < 1 ? '<1%' : `${Math.round(p)}%`; };
  const fillIcons = (root = document) => $$('[data-icon]', root).forEach((el) => { if (!el.firstChild) el.innerHTML = icon(el.dataset.icon); });

  const CATS = [
    { id: 'food', name: 'Oziq-ovqat', icon: 'food', color: '#34d399' },
    { id: 'transport', name: 'Transport', icon: 'taxi', color: '#60a5fa' },
    { id: 'home', name: 'Uy', icon: 'home', color: '#fbbf24' },
    { id: 'fun', name: "Ko'ngilochar", icon: 'fun', color: '#f472b6' },
    { id: 'health', name: "Sog'liq", icon: 'health', color: '#fb7185' },
    { id: 'study', name: "Ta'lim", icon: 'study', color: '#a78bfa' },
    { id: 'other', name: 'Boshqa', icon: 'other', color: '#94a3b8' },
  ];
  const cat = (id) => CATS.find((c) => c.id === id) || CATS[CATS.length - 1];

  // ---------- storage (tables: tasks, expenses, habitLogs) ----------
  const KEY = 'daywise-v2'; // v2: no demo data, starts empty
  const db = Object.assign({ tasks: [], expenses: [], habitLogs: [], seq: 1, onboarded: false, reminders: false, profile: null }, JSON.parse(localStorage.getItem(KEY) || '{}'));
  const save = () => localStorage.setItem(KEY, JSON.stringify(db));
  const nextId = () => db.seq++;

  const Tasks = {
    add(t) { const task = { id: nextId(), isDone: false, estimatedCost: null, isRepeating: false, ...t }; db.tasks.push(task); save(); return task; },
    update(id, patch) { Object.assign(db.tasks.find((t) => t.id === id), patch); save(); },
    remove(id) {
      db.tasks = db.tasks.filter((t) => t.id !== id);
      db.habitLogs = db.habitLogs.filter((l) => l.taskId !== id);
      db.expenses.forEach((e) => { if (e.taskId === id) e.taskId = null; }); // keep money history
      save();
    },
  };
  const Expenses = {
    add(e) { const ex = { id: nextId(), note: '', taskId: null, ...e }; db.expenses.push(ex); save(); return ex; },
    remove(id) { db.expenses = db.expenses.filter((e) => e.id !== id); save(); },
    removeForTask(taskId, date) { db.expenses = db.expenses.filter((e) => !(e.taskId === taskId && (!date || e.date === date))); save(); },
  };
  const Habits = {
    doneOn: (taskId, date) => db.habitLogs.some((l) => l.taskId === taskId && l.date === date),
    toggle(taskId, date) {
      if (Habits.doneOn(taskId, date)) { db.habitLogs = db.habitLogs.filter((l) => !(l.taskId === taskId && l.date === date)); save(); return false; }
      db.habitLogs.push({ taskId, date }); save(); return true;
    },
    streak(taskId) {
      let d = dayKey();
      if (!Habits.doneOn(taskId, d)) d = addDays(d, -1); // today not done yet doesn't break the streak
      let n = 0;
      while (Habits.doneOn(taskId, d)) { n++; d = addDays(d, -1); }
      return n;
    },
  };

  // ---------- toast & confetti ----------
  let toastTimer;
  const toast = (msg) => {
    const el = $('#toast'); el.textContent = msg; el.classList.add('show');
    clearTimeout(toastTimer); toastTimer = setTimeout(() => el.classList.remove('show'), 2200);
  };
  const burst = (x, y) => {
    const colors = ['#c6f432', '#ffffff', '#60a5fa', '#f472b6'];
    for (let i = 0; i < 14; i++) {
      const p = document.createElement('i'); p.className = 'burst';
      const a = (Math.PI * 2 * i) / 14, r = 40 + Math.random() * 30;
      p.style.cssText = `left:${x}px;top:${y}px;background:${colors[i % 4]};--dx:${Math.cos(a) * r}px;--dy:${Math.sin(a) * r}px`;
      document.body.appendChild(p); setTimeout(() => p.remove(), 750);
    }
  };
  const haptic = (ms = 8) => navigator.vibrate && navigator.vibrate(ms);

  // ================= SPLASH =================
  const title = $('.splash-title');
  'DayWise'.split('').forEach((ch, i) => { const s = document.createElement('span'); s.textContent = ch; s.style.animationDelay = `${0.35 + i * 0.06}s`; title.appendChild(s); });
  fillIcons();
  setTimeout(() => {
    $('#splash').classList.add('out');
    setTimeout(() => { $('#splash').remove(); !db.onboarded ? openOnboarding() : !db.profile ? openSetup() : openApp(); }, 450);
  }, 1900);

  // ================= ONBOARDING =================
  function openOnboarding() {
    const ob = $('#onboarding'); ob.classList.remove('hidden');
    const track = $('#obTrack'), slides = $$('.ob-slide'), dots = $$('#obDots i'), next = $('#obNext');
    let idx = 0, streakTimer;
    const go = (i) => {
      idx = Math.max(0, Math.min(slides.length - 1, i));
      track.style.transform = `translateX(${-idx * 100}%)`;
      slides.forEach((s, j) => s.classList.toggle('active', j === idx));
      dots.forEach((d, j) => d.classList.toggle('on', j === idx));
      const last = idx === slides.length - 1;
      next.classList.toggle('final', last);
      next.firstElementChild.textContent = last ? 'Boshlash' : 'Keyingi';
      clearInterval(streakTimer);
      if (last) { // animate the streak counter + week dots
        let n = 0; const wd = $$('.week-dots i'); wd.forEach((w) => w.classList.remove('on'));
        $('#obStreak').textContent = 0;
        streakTimer = setInterval(() => { n++; $('#obStreak').textContent = n; wd[n - 1] && wd[n - 1].classList.add('on'); if (n >= 7) clearInterval(streakTimer); }, 220);
      }
    };
    const finish = () => {
      clearInterval(streakTimer);
      db.onboarded = true; save();
      ob.style.transition = 'opacity .4s, transform .4s'; ob.style.opacity = 0; ob.style.transform = 'scale(.96)';
      setTimeout(() => { ob.remove(); db.profile ? openApp() : openSetup(); }, 380);
    };
    next.onclick = () => (idx === slides.length - 1 ? finish() : go(idx + 1));
    $('#obSkip').onclick = finish;

    // swipe between slides
    const vp = $('#obViewport'); let sx = null, dx = 0;
    vp.addEventListener('pointerdown', (e) => { sx = e.clientX; dx = 0; track.classList.add('dragging'); vp.setPointerCapture(e.pointerId); });
    vp.addEventListener('pointermove', (e) => { if (sx === null) return; dx = e.clientX - sx; track.style.transform = `translateX(calc(${-idx * 100}% + ${dx}px))`; });
    const end = () => { if (sx === null) return; track.classList.remove('dragging'); sx = null; if (Math.abs(dx) > 50) go(idx + (dx < 0 ? 1 : -1)); else go(idx); };
    vp.addEventListener('pointerup', end); vp.addEventListener('pointercancel', end);
    requestAnimationFrame(() => go(0));
  }

  // ================= SETUP: name, goal, average spending =================
  const GOALS = [
    { id: 'save', name: 'Pul tejash', icon: 'coin', color: '#34d399' },
    { id: 'control', name: 'Xarajatni nazorat qilish', icon: 'wallet', color: '#60a5fa' },
    { id: 'plan', name: 'Kunni rejalash', icon: 'calendar', color: '#a78bfa' },
    { id: 'habit', name: 'Odat shakllantirish', icon: 'flame', color: '#fb923c' },
  ];
  const goalName = (id) => (GOALS.find((g) => g.id === id) || {}).name || '';
  const NAME_RE = /^[\p{L}'ʻʼ‘’ -]{2,30}$/u;
  const goalsHTML = (sel) => GOALS.map((g) => `<button type="button" class="goal ${g.id === sel ? 'on' : ''}" data-goal="${g.id}" style="--c:${g.color}"><span>${icon(g.icon)}</span>${g.name}</button>`).join('');
  const markErr = (input, msg) => { const f = input.closest('.field'); f.classList.remove('invalid'); void f.offsetWidth; f.classList.add('invalid'); $('.err', f).textContent = msg; };
  const unErr = (root) => $$('.field', root).forEach((f) => { f.classList.remove('invalid'); const e = $('.err', f); if (e) e.textContent = ''; });
  const cap = (v) => v.trim().replace(/\s+/g, ' ').replace(/(^|[\s-])(\p{L})/gu, (m, a, b) => a + b.toUpperCase());

  /** Wires a daily + monthly pair: typing one fills the other (x30) until the user edits it by hand. */
  function linkAmounts(daily, monthly) {
    let dTouched = false, mTouched = false;
    daily.oninput = (e) => {
      moneyMask(e); dTouched = true; unErr(daily.closest('form'));
      const v = parseAmount(daily.value);
      if (!mTouched) monthly.value = v ? fmt(v * 30) : '';
    };
    monthly.oninput = (e) => {
      moneyMask(e); mTouched = true; unErr(monthly.closest('form'));
      const v = parseAmount(monthly.value);
      if (!dTouched) daily.value = v ? fmt(Math.round(v / 30)) : '';
    };
    return () => { dTouched = !!daily.value; mTouched = !!monthly.value; };
  }
  function checkProfile(f, l, goal, goalBox, d, m) {
    let ok = true;
    if (!NAME_RE.test(f.value.trim())) { markErr(f, 'Ismingizni yozing (faqat harflar, kamida 2 ta)'); ok = false; }
    if (!NAME_RE.test(l.value.trim())) { markErr(l, 'Familiyangizni yozing (faqat harflar, kamida 2 ta)'); ok = false; }
    if (goalBox && !goal) { const fld = goalBox.closest('.field'); fld.classList.remove('invalid'); void fld.offsetWidth; fld.classList.add('invalid'); const e = $('.err', fld); if (e) e.textContent = 'Maqsadni tanlang'; ok = false; }
    const dv = parseAmount(d.value), mv = parseAmount(m.value);
    if (!dv) { markErr(d, 'Kunlik summani yozing'); ok = false; }
    if (!mv) { markErr(m, 'Oylik summani yozing'); ok = false; }
    if (dv && mv && mv < dv) { markErr(m, "Oylik summa kunlikdan kam bo'lmasin"); ok = false; }
    if (!ok) haptic(30);
    return ok;
  }

  function openSetup() {
    const el = $('#setup'); el.classList.remove('hidden'); fillIcons(el);
    const track = $('#setupTrack'), dots = $$('.setup-steps i', el), back = $('#setupBack');
    let goal = null;
    const step = (i) => {
      track.style.transform = `translateX(${-i * 100}%)`;
      dots.forEach((d, j) => d.classList.toggle('on', j === i));
      back.classList.toggle('hidden', i === 0);
    };
    $('#pGoals').innerHTML = goalsHTML(null);
    $('#pGoals').onclick = (e) => {
      const b = e.target.closest('.goal'); if (!b) return;
      goal = b.dataset.goal; $$('.goal', $('#pGoals')).forEach((g) => g.classList.toggle('on', g === b));
      const f = $('#pGoals').closest('.field'); f.classList.remove('invalid'); $('.err', f).textContent = '';
    };
    linkAmounts($('#pDaily'), $('#pMonthly'));
    $$('#stepName input').forEach((i) => (i.oninput = () => unErr($('#stepName'))));
    back.onclick = () => step(0);
    $('#stepName').onsubmit = (e) => {
      e.preventDefault(); unErr($('#stepName'));
      let ok = true;
      if (!NAME_RE.test($('#pFirst').value.trim())) { markErr($('#pFirst'), 'Ismingizni yozing (faqat harflar, kamida 2 ta)'); ok = false; }
      if (!NAME_RE.test($('#pLast').value.trim())) { markErr($('#pLast'), 'Familiyangizni yozing (faqat harflar, kamida 2 ta)'); ok = false; }
      if (!ok) return haptic(30);
      $('#stepGoal h2').innerHTML = `${esc(cap($('#pFirst').value))}, maqsadingiz <span class="grad">nima?</span>`;
      step(1);
    };
    $('#stepGoal').onsubmit = (e) => {
      e.preventDefault(); unErr($('#stepGoal'));
      if (!checkProfile($('#pFirst'), $('#pLast'), goal, $('#pGoals'), $('#pDaily'), $('#pMonthly'))) return;
      db.profile = { first: cap($('#pFirst').value), last: cap($('#pLast').value), goal, daily: parseAmount($('#pDaily').value), monthly: parseAmount($('#pMonthly').value) };
      save();
      el.style.transition = 'opacity .4s, transform .4s'; el.style.opacity = 0; el.style.transform = 'scale(.96)';
      setTimeout(() => { el.classList.add('hidden'); openApp(); toast(`Xush kelibsiz, ${db.profile.first}!`); }, 380);
    };
  }

  // ----- profile (tap the avatar on Bugun) -----
  const initials = () => (db.profile ? (db.profile.first[0] + db.profile.last[0]).toUpperCase() : '');
  const syncAvatar = () => { $('#avatarBtn').textContent = initials(); };
  let editGoal = null;
  const resetEditLinks = linkAmounts($('#eDaily'), $('#eMonthly'));
  function openProfile() {
    const p = db.profile; editGoal = p.goal;
    $('#profileAvatar').textContent = initials();
    $('#profileName').textContent = `${p.first} ${p.last}`;
    $('#profileGoalText').textContent = goalName(p.goal);
    $('#eFirst').value = p.first; $('#eLast').value = p.last;
    $('#eDaily').value = fmt(p.daily); $('#eMonthly').value = fmt(p.monthly);
    resetEditLinks();
    $('#eGoals').innerHTML = goalsHTML(p.goal);
    unErr($('#profileForm'));
    $('#profileSheet').classList.remove('hidden');
  }
  const closeProfile = () => { const s = $('#profileForm'); s.classList.add('closing'); setTimeout(() => { s.classList.remove('closing'); $('#profileSheet').classList.add('hidden'); }, 280); };
  $('#avatarBtn').onclick = openProfile;
  $('#eCancel').onclick = closeProfile;
  $('#profileSheet').addEventListener('click', (e) => { if (e.target.id === 'profileSheet') closeProfile(); });
  $('#eGoals').onclick = (e) => { const b = e.target.closest('.goal'); if (!b) return; editGoal = b.dataset.goal; $$('.goal', $('#eGoals')).forEach((g) => g.classList.toggle('on', g === b)); };
  $$('#eFirst, #eLast').forEach((i) => (i.oninput = () => unErr($('#profileForm'))));
  $('#profileForm').addEventListener('submit', (e) => {
    e.preventDefault(); unErr($('#profileForm'));
    if (!checkProfile($('#eFirst'), $('#eLast'), editGoal, null, $('#eDaily'), $('#eMonthly'))) return;
    db.profile = { first: cap($('#eFirst').value), last: cap($('#eLast').value), goal: editGoal, daily: parseAmount($('#eDaily').value), monthly: parseAmount($('#eMonthly').value) };
    save(); lastPart = null; tickClock(); syncAvatar(); renderAll();
    toast('Profil saqlandi'); closeProfile();
  });

  // ================= APP / NAV =================
  // tabs: 0 Bugun · 1 Xarajat · 2 Asosiy (centre, default) · 3 Odatlar · 4 Qo'shish
  const N = 5, HOME = 2;
  let tab = -1;
  const screens = $$('.screen');
  const navItems = $$('.nav-item');

  function openApp() {
    $('#app').classList.remove('hidden');
    syncAvatar(); lastPart = null; tickClock();
    setTab(HOME, true);
    placeBubble(HOME);
  }

  function setTab(i, silent) {
    if (i === tab) return;
    tab = i;
    screens.forEach((s, j) => s.classList.toggle('active', j === i));
    navItems.forEach((n, j) => n.classList.toggle('on', j === i));
    $('#habitFab').classList.toggle('show', i === 3);
    if (!silent) haptic();
    renderTab(i);
  }
  const go = (i) => { setTab(i); placeBubble(i); };
  function renderTab(i) { [renderToday, renderExpenses, renderHome, renderHabits, renderAdd][i](); }
  function renderAll() { if (tab >= 0) renderTab(tab); }

  // ----- draggable glass bar -----
  const nav = $('#nav'), bubble = $('#bubble');
  // phones: horizontal bottom bar · desktop (>= 900px): vertical sidebar. Same drag logic on one axis.
  const wide = matchMedia('(min-width: 900px)');
  const pos = (e) => (wide.matches ? e.clientY : e.clientX);
  const geo = () => { const r = nav.getBoundingClientRect(); return wide.matches ? { start: r.top + 6, w: (r.height - 12) / N } : { start: r.left + 6, w: (r.width - 12) / N }; };
  const move = (v) => (wide.matches ? `translateY(${v}px)` : `translateX(${v}px)`);
  const placeBubble = (i) => { bubble.style.transform = move(i * geo().w); };
  let drag = null;
  nav.addEventListener('pointerdown', (e) => {
    const g = geo();
    drag = { start: pos(e), moved: false, g, offset: pos(e) - (g.start + tab * g.w) };
    nav.setPointerCapture(e.pointerId);
  });
  nav.addEventListener('pointermove', (e) => {
    if (!drag) return;
    if (!drag.moved && Math.abs(pos(e) - drag.start) < 6) return;
    const { g } = drag;
    if (!drag.moved) {
      drag.moved = true; nav.classList.add('dragging');
      if (drag.offset < 0 || drag.offset > g.w) drag.offset = g.w / 2; // grab under the pointer
    }
    const x = Math.max(0, Math.min(g.w * (N - 1), pos(e) - g.start - drag.offset));
    bubble.style.transform = move(x);
    const idx = Math.round(x / g.w); // the section under the bubble opens live
    if (idx !== tab) setTab(idx);
  });
  const endDrag = (e) => {
    if (!drag) return;
    const { g, moved } = drag; drag = null;
    nav.classList.remove('dragging');
    if (!moved) setTab(Math.max(0, Math.min(N - 1, Math.floor((pos(e) - g.start) / g.w))));
    placeBubble(tab);
  };
  wide.addEventListener('change', () => { bubble.style.transition = 'none'; placeBubble(tab); requestAnimationFrame(() => (bubble.style.transition = '')); });
  nav.addEventListener('pointerup', endDrag);
  nav.addEventListener('pointercancel', endDrag);
  window.addEventListener('resize', () => placeBubble(tab));
  $$('[data-goto]').forEach((b) => (b.onclick = () => go(Number(b.dataset.goto))));

  // ================= shared rows =================
  function taskRow(t) {
    const c = cat(t.category), late = !t.isDone && t.dueDate < dayKey();
    const spent = db.expenses.filter((e) => e.taskId === t.id).reduce((s, e) => s + e.amount, 0);
    // open tasks show the planned price in the sub-line so the title keeps its room
    const amt = t.isDone && spent ? short(spent) : '';
    const est = !t.isDone && t.estimatedCost ? ` · ~${short(t.estimatedCost)}` : '';
    const sub = (late ? `Kechikkan · ${niceDate(t.dueDate)}` : t.isDone ? `Bajarildi · ${c.name}` : c.name) + est;
    return `<li class="row ${t.isDone ? 'done' : ''}" data-id="${t.id}">
      <button class="check ${t.isDone ? 'on' : ''}" data-act="toggle" aria-label="Bajarildi"><span>${icon('check')}</span></button>
      <span class="cat-ic" style="--c:${c.color}">${icon(c.icon)}</span>
      <div class="row-main"><b>${esc(t.title)}</b><small class="${late ? 'badge-late' : ''}">${sub}</small></div>
      <span class="row-amt ${t.isDone ? '' : 'muted'}">${amt}</span>
      <button class="del" data-act="del-task" aria-label="O'chirish">${icon('trash')}</button>
    </li>`;
  }
  function expenseRow(e) {
    const c = cat(e.category), task = e.taskId && db.tasks.find((t) => t.id === e.taskId);
    const label = e.note || (task ? task.title : c.name);
    return `<li class="row no-check" data-id="${e.id}">
      <span class="cat-ic" style="--c:${c.color}">${icon(c.icon)}</span>
      <div class="row-main"><b>${esc(label)}</b><small>${niceDate(e.date)}${task ? ' · vazifadan' : ''}</small></div>
      <span class="row-amt">−${short(e.amount)}</span>
      <button class="del" data-act="del-exp" aria-label="O'chirish">${icon('trash')}</button>
    </li>`;
  }
  const empty = (ic, text) => `<li class="empty"><span class="e-ic">${icon(ic)}</span>${text}</li>`;

  const shown = new WeakMap();
  function animateNumber(el, to, f = fmt) {
    const from = shown.get(el) || 0; shown.set(el, to);
    const t0 = performance.now(), dur = 700;
    const step = (now) => { const p = Math.min(1, (now - t0) / dur), e = 1 - Math.pow(1 - p, 3); el.textContent = f(from + (to - from) * e); if (p < 1) requestAnimationFrame(step); };
    requestAnimationFrame(step);
  }
  const later = (fn) => requestAnimationFrame(() => requestAnimationFrame(fn));

  // ================= 0 · TODAY =================
  const DAYPARTS = [
    { from: 5, to: 11, text: 'Xayrli tong', icon: 'sunrise', g: 'linear-gradient(135deg,#ffb86b,#ff7a8a)' },
    { from: 11, to: 17, text: 'Xayrli kun', icon: 'sun', g: 'linear-gradient(135deg,#ffcf5a,#ff9f43)' },
    { from: 17, to: 22, text: 'Xayrli kech', icon: 'sunset', g: 'linear-gradient(135deg,#ff8a65,#8f6bff)' },
    { from: 22, to: 29, text: 'Xayrli tun', icon: 'moon', g: 'linear-gradient(135deg,#4c4bb8,#1e1b4b)' },
  ];
  let selDay = dayKey(), calOpen = false, calAnchor = dayKey();
  let lastPart = null, lastDay = dayKey();
  function tickClock() { // device time, every second
    const now = new Date(), h = now.getHours(), hh = h < 5 ? h + 24 : h;
    $('#clock').textContent = `${pad(h)}:${pad(now.getMinutes())}`;
    $('#todayDate').textContent = `${WEEK[now.getDay()]}, ${now.getDate()}-${MONTHS[now.getMonth()]}`;
    const part = DAYPARTS.find((p) => hh >= p.from && hh < p.to);
    if (part !== lastPart) {
      lastPart = part;
      $('#greeting').textContent = db.profile ? `${part.text}, ${db.profile.first}` : part.text;
      fitTitle($('#greeting'));
      const gi = $('#greetIcon'); gi.innerHTML = icon(part.icon); gi.style.setProperty('--tg', part.g);
    }
    if (dayKey() !== lastDay) { if (selDay === lastDay) selDay = dayKey(); lastDay = dayKey(); renderAll(); }
  }
  /** Shrinks a one-line title until it fits (min 17px), like Android's auto-size text. */
  function fitTitle(el) {
    el.style.fontSize = '';
    requestAnimationFrame(() => {
      let size = parseFloat(getComputedStyle(el).fontSize);
      while (el.scrollWidth > el.clientWidth + 1 && size > 17) { size -= 1; el.style.fontSize = size + 'px'; }
    });
  }
  window.addEventListener('resize', () => fitTitle($('#greeting')));
  tickClock(); setInterval(tickClock, 1000);

  const WEEK_MON = ['Du', 'Se', 'Ch', 'Pa', 'Ju', 'Sh', 'Ya'];
  $('#calNames').innerHTML = WEEK_MON.map((d) => `<span>${d}</span>`).join('');
  const mondayOf = (k) => addDays(k, -((fromKey(k).getDay() + 6) % 7));
  function renderCalendar() {
    const a = fromKey(calAnchor);
    const mn = MONTHS[a.getMonth()];
    $('#calLabel').textContent = `${mn[0].toUpperCase() + mn.slice(1)} ${a.getFullYear()}`;
    $('#calToggle').setAttribute('aria-expanded', calOpen);
    const start = calOpen ? mondayOf(`${a.getFullYear()}-${pad(a.getMonth() + 1)}-01`) : mondayOf(calAnchor);
    const t = dayKey(), month = a.getMonth();
    let html = '';
    for (let i = 0; i < (calOpen ? 42 : 7); i++) {
      const k = addDays(start, i), d = fromKey(k);
      if (calOpen && i % 7 === 0 && i >= 28 && d.getMonth() !== month) break;
      const tasks = db.tasks.filter((x) => !x.isRepeating && x.dueDate === k);
      const dot = tasks.length ? `<span class="dot ${tasks.every((x) => x.isDone) ? 'all-done' : ''}"></span>` : '';
      const cls = [k === t && 'today', k === selDay && 'sel', calOpen && d.getMonth() !== month && 'muted'].filter(Boolean).join(' ');
      html += `<button class="cal-day ${cls}" data-day="${k}">${d.getDate()}${dot}</button>`;
    }
    const grid = $('#calGrid'), before = grid.offsetHeight;
    grid.innerHTML = html;
    const after = grid.scrollHeight;
    if (before && before !== after) { grid.style.height = before + 'px'; requestAnimationFrame(() => (grid.style.height = after + 'px')); }
  }
  $('#calGrid').addEventListener('transitionend', (e) => { if (e.propertyName === 'height') e.currentTarget.style.height = ''; });
  $('#calGrid').onclick = (e) => { const b = e.target.closest('.cal-day'); if (!b) return; selDay = calAnchor = b.dataset.day; haptic(); renderToday(); };
  $('#calToggle').onclick = () => { calOpen = !calOpen; calAnchor = selDay; renderCalendar(); };
  const shiftCal = (dir) => {
    if (calOpen) { const a = fromKey(calAnchor); a.setDate(1); a.setMonth(a.getMonth() + dir); calAnchor = dayKey(a); }
    else calAnchor = addDays(calAnchor, 7 * dir);
    renderCalendar();
  };
  $('#calPrev').onclick = () => shiftCal(-1);
  $('#calNext').onclick = () => shiftCal(1);
  $('#addForDay').onclick = () => { setKind('task'); setFormDate(selDay); go(4); };

  function renderToday() {
    const t = dayKey();
    const todays = db.tasks.filter((x) => !x.isRepeating && (x.dueDate === t || (x.dueDate < t && !x.isDone)));
    animateNumber($('#spentToday'), db.expenses.filter((e) => e.date === t).reduce((s, e) => s + e.amount, 0));
    const spentT = db.expenses.filter((e) => e.date === t).reduce((s, e) => s + e.amount, 0);
    const daily = db.profile ? db.profile.daily : 0, leftT = daily - spentT;
    $('#dayLeft').textContent = !daily ? '—' : som(Math.abs(leftT));
    $('#dayLeft').classList.toggle('over', leftT < 0);
    $('#dayLeft').previousElementSibling.textContent = leftT < 0 ? 'Kunlik limitdan oshdi' : 'Kunlik limitdan qoldi';
    const dm = $('#dayMeter'); dm.classList.toggle('over', leftT < 0); later(() => (dm.style.width = `${daily ? Math.min(100, (spentT / daily) * 100) : 0}%`));
    $('#tasksDone').textContent = `${todays.filter((x) => x.isDone).length} / ${todays.length}`;

    const list = db.tasks.filter((x) => !x.isRepeating && (x.dueDate === selDay || (selDay === t && x.dueDate < t && !x.isDone)))
      .sort((a, b) => a.isDone - b.isDone || a.dueDate.localeCompare(b.dueDate));
    $('#dayTitle').textContent = selDay === t ? 'Bugungi vazifalar' : `${niceDate(selDay)} vazifalari`;
    $('#todayTasks').innerHTML = list.length ? list.map(taskRow).join('') : empty('calendar', "Bu kunga vazifa yo'q");
    renderCalendar();
  }

  // ================= month cursor (shared by Asosiy and Xarajat) =================
  const monthCursor = new Date(); monthCursor.setDate(1);
  const monthPrefix = (d = monthCursor) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}`;
  $$('[data-month]').forEach((b) => (b.onclick = () => { monthCursor.setMonth(monthCursor.getMonth() + Number(b.dataset.month)); renderTab(tab); }));
  const setMonthLabels = () => $$('.month-label').forEach((h) => (h.textContent = `${MONTHS[monthCursor.getMonth()]} ${monthCursor.getFullYear()}`));
  const monthGroups = (list) => {
    const total = list.reduce((s, e) => s + e.amount, 0);
    const groups = CATS.map((c) => ({ c, items: list.filter((e) => e.category === c.id).sort((a, b) => b.date.localeCompare(a.date) || b.id - a.id) }))
      .map((g) => ({ ...g, sum: g.items.reduce((s, e) => s + e.amount, 0) })).filter((g) => g.sum > 0).sort((a, b) => b.sum - a.sum);
    return { total, groups };
  };

  // ================= 2 · HOME (monthly overview) =================
  let selBar = null;
  function renderHome() {
    setMonthLabels();
    const P = monthPrefix(), t = dayKey();
    const daysInMonth = new Date(monthCursor.getFullYear(), monthCursor.getMonth() + 1, 0).getDate();
    const isCurrent = P === t.slice(0, 7), isFuture = P > t.slice(0, 7);
    const elapsed = isCurrent ? new Date().getDate() : isFuture ? 0 : daysInMonth;

    const exps = db.expenses.filter((e) => e.date.startsWith(P));
    const { total, groups } = monthGroups(exps);
    animateNumber($('#homeTotal'), total);
    $('#homeAvg').textContent = short(elapsed ? total / elapsed : 0);
    const monthly = db.profile ? db.profile.monthly : 0, leftM = monthly - total;
    $('#homeLeft').textContent = !monthly ? '—' : short(Math.abs(leftM));
    $('#homeLeft').classList.toggle('over', leftM < 0);
    $('#homeLeft').previousElementSibling.textContent = leftM < 0 ? 'Limitdan oshdi' : 'Limitdan qoldi';
    const mm = $('#monthMeter'); mm.classList.toggle('over', leftM < 0); later(() => (mm.style.width = `${monthly ? Math.min(100, (total / monthly) * 100) : 0}%`));
    const pd = new Date(monthCursor); pd.setMonth(pd.getMonth() - 1);
    const prev = db.expenses.filter((e) => e.date.startsWith(monthPrefix(pd))).reduce((s, e) => s + e.amount, 0);
    $('#homeTrend').textContent = prev ? `${total >= prev ? '+' : '−'}${Math.abs(Math.round(((total - prev) / prev) * 100))}%` : '—';

    // tiles
    const mt = db.tasks.filter((x) => !x.isRepeating && x.dueDate.startsWith(P)), md = mt.filter((x) => x.isDone).length;
    $('#tTasks').textContent = `${md} / ${mt.length}`;
    const habits = db.tasks.filter((x) => x.isRepeating);
    const logs = db.habitLogs.filter((l) => l.date.startsWith(P) && habits.some((h) => h.id === l.taskId)).length;
    const hp = habits.length && elapsed ? Math.min(100, Math.round((logs / (habits.length * elapsed)) * 100)) : 0;
    $('#tHabits').textContent = `${hp}%`;
    const planned = mt.filter((x) => x.isDone && x.estimatedCost);
    const est = planned.reduce((s, x) => s + x.estimatedCost, 0);
    const act = planned.reduce((s, x) => s + db.expenses.filter((e) => e.taskId === x.id).reduce((a, e) => a + e.amount, 0), 0);
    $('#tPlan').textContent = planned.length ? short(act) : '—';
    const note = $('#tPlanNote');
    if (!planned.length) { note.textContent = "Narxli vazifa yo'q"; note.className = ''; }
    else { const diff = act - est; note.textContent = diff > 0 ? `Rejadan ${short(diff)} ko'p` : diff < 0 ? `${short(-diff)} tejaldi` : 'Rejaga teng'; note.className = diff > 0 ? 'bad' : 'good'; }
    $('#tCount').textContent = exps.length;
    $('#tCountNote').textContent = `${exps.filter((e) => e.taskId).length} tasi vazifadan`;
    later(() => { $('#tTasksBar').style.width = `${mt.length ? (md / mt.length) * 100 : 0}%`; $('#tHabitsBar').style.width = `${hp}%`; });

    // daily bars
    const sums = [...Array(daysInMonth)].map((_, i) => exps.filter((e) => e.date === `${P}-${pad(i + 1)}`).reduce((s, e) => s + e.amount, 0));
    const max = Math.max(...sums, 1);
    $('#dayBars').innerHTML = sums.map((v, i) => `<button class="${`${P}-${pad(i + 1)}` === t ? 'today' : ''} ${selBar === i ? 'sel' : ''}" data-i="${i}" aria-label="${i + 1}-kun"><i style="height:0"></i></button>`).join('');
    later(() => $$('#dayBars i').forEach((b, i) => (b.style.height = `${Math.max(3, (sums[i] / max) * 100)}%`)));
    $('#barsAxis').innerHTML = [1, 8, 15, 22, daysInMonth].map((d) => `<span>${d}</span>`).join('');
    const info = (i) => `${i + 1}-${MONTHS[monthCursor.getMonth()].slice(0, 3)}: ${short(sums[i])}`;
    const top = sums.indexOf(Math.max(...sums));
    $('#barInfo').textContent = selBar !== null && selBar < daysInMonth ? info(selBar) : total ? `Eng ko'p: ${info(top)}` : '';
    $('#dayBars').onclick = (e) => { const b = e.target.closest('button'); if (!b) return; const i = Number(b.dataset.i); selBar = selBar === i ? null : i; $$('#dayBars button').forEach((x, j) => x.classList.toggle('sel', j === selBar)); $('#barInfo').textContent = selBar === null ? `Eng ko'p: ${info(top)}` : info(i); };

    // categories
    $('#homeCats').innerHTML = groups.length ? groups.map((g) => `
      <div class="cat-line" style="--c:${g.c.color}">
        <span class="cat-ic" style="--c:${g.c.color}">${icon(g.c.icon)}</span>
        <b>${g.c.name}<span class="pct">${pct(g.sum, total)}</span></b>
        <em>${fmt(g.sum)}</em>
        <div class="meter"><i data-w="${(g.sum / total) * 100}"></i></div>
      </div>`).join('') : `<p class="empty" style="margin:10px 0">Bu oyda xarajat yo'q</p>`;
    later(() => $$('#homeCats .meter i').forEach((b) => (b.style.width = b.dataset.w + '%')));
  }

  // ================= 1 · EXPENSES =================
  function renderExpenses() {
    setMonthLabels();
    const { total, groups } = monthGroups(db.expenses.filter((e) => e.date.startsWith(monthPrefix())));
    $('#mTotal').textContent = short(total);
    const C = 2 * Math.PI * 46; let off = 0;
    let svg = `<circle cx="60" cy="60" r="46" stroke="rgba(255,255,255,.07)"/>`;
    groups.forEach((g) => {
      const len = (g.sum / total) * C, gap = groups.length > 1 ? 2 : 0;
      svg += `<circle cx="60" cy="60" r="46" stroke="${g.c.color}" stroke-dasharray="0 ${C}" stroke-dashoffset="${-off}" data-len="${Math.max(0, len - gap)}"/>`;
      off += len;
    });
    $('#donut').innerHTML = svg;
    later(() => $$('#donut circle[data-len]').forEach((c) => c.setAttribute('stroke-dasharray', `${c.dataset.len} ${C}`)));
    $('#legend').innerHTML = groups.length
      ? groups.slice(0, 5).map((g) => `<li style="--c:${g.c.color}"><i></i><span>${g.c.name}</span>${pct(g.sum, total)}</li>`).join('')
      : `<li style="grid-template-columns:1fr"><span>Bu oyda xarajat yo'q</span></li>`;
    $('#catGroups').innerHTML = groups.map((g) => `
      <div class="block">
        <div class="block-head group-head"><h3><span class="cat-ic" style="--c:${g.c.color}">${icon(g.c.icon)}</span>${g.c.name}<small>${g.items.length} ta</small></h3><em>${som(g.sum)}</em></div>
        <ul class="list">${g.items.map(expenseRow).join('')}</ul>
      </div>`).join('') || `<ul class="list">${empty('wallet', "Xarajat qo'shish uchun «Qo'shish» bo'limiga o'ting")}</ul>`;
  }

  // ================= 3 · HABITS =================
  function renderHabits(bumpId) {
    const t = dayKey(), habits = db.tasks.filter((x) => x.isRepeating);
    const doneToday = habits.filter((h) => Habits.doneOn(h.id, t)).length;
    $('#hDone').textContent = `${doneToday} / ${habits.length}`;
    $('#hBest').textContent = `${Math.max(0, ...habits.map((h) => Habits.streak(h.id)))} kun`;
    const week = habits.length ? habits.reduce((s, h) => s + [...Array(7)].filter((_, i) => Habits.doneOn(h.id, addDays(t, -i))).length, 0) / (habits.length * 7) : 0;
    $('#hWeek').textContent = `${Math.round(week * 100)}%`;
    $('#habitList').innerHTML = habits.length ? habits.map((h) => {
      const c = cat(h.category), s = Habits.streak(h.id), on = Habits.doneOn(h.id, t);
      const days = [...Array(7)].map((_, i) => { const k = addDays(t, i - 6); return `<i class="${Habits.doneOn(h.id, k) ? 'on' : ''} ${k === t ? 'today' : ''}">${WEEK_SHORT[fromKey(k).getDay()]}</i>`; }).join('');
      return `<li class="row habit" data-id="${h.id}">
        <button class="check warm ${on ? 'on' : ''}" data-act="habit" aria-label="Bugun bajarildi"><span>${icon('check')}</span></button>
        <div class="row-main"><b>${esc(h.title)}</b><small>${c.name}${h.estimatedCost ? ` · ~${fmt(h.estimatedCost)} so'm` : ''}</small></div>
        <span class="streak ${s ? '' : 'zero'} ${bumpId === h.id ? 'bump' : ''}"><span>${icon('flame')}</span>${s} kun</span>
        <button class="del" data-act="del-task" aria-label="O'chirish">${icon('trash')}</button>
        <div class="days">${days}</div>
      </li>`;
    }).join('') : empty('flame', "Hali odat yo'q. Pastdagi + tugmasini bosing");
  }

  // new habit popup
  let habitCat = 'health';
  const openHabitSheet = () => {
    $('#habitForm').reset(); $('#hErr').textContent = ''; $('#hTitle').closest('.field').classList.remove('invalid');
    habitCat = 'health'; $('#hCats').innerHTML = chipsHTML(habitCat);
    $('#habitSheet').classList.remove('hidden');
    setTimeout(() => $('#hTitle').focus(), 350);
  };
  const closeHabitSheet = () => {
    const s = $('#habitForm'); s.classList.add('closing');
    setTimeout(() => { s.classList.remove('closing'); $('#habitSheet').classList.add('hidden'); }, 280);
  };
  $('#habitFab').onclick = openHabitSheet;
  $('#hCancel').onclick = closeHabitSheet;
  $('#habitSheet').addEventListener('click', (e) => { if (e.target.id === 'habitSheet') closeHabitSheet(); });
  $('#hAmount').addEventListener('input', moneyMask);
  $('#hTitle').addEventListener('input', () => { $('#hErr').textContent = ''; $('#hTitle').closest('.field').classList.remove('invalid'); });
  $('#habitForm').addEventListener('submit', (e) => {
    e.preventDefault();
    const v = $('#hTitle').value.trim();
    if (v.length < 2) { $('#hErr').textContent = 'Odat nomini yozing (kamida 2 ta harf)'; const f = $('#hTitle').closest('.field'); f.classList.remove('invalid'); void f.offsetWidth; f.classList.add('invalid'); haptic(30); return; }
    const amount = parseAmount($('#hAmount').value);
    Tasks.add({ title: v, dueDate: dayKey(), category: habitCat, isRepeating: true, estimatedCost: amount || null });
    toast("Odat qo'shildi"); closeHabitSheet(); renderHabits();
  });

  // ================= list actions (delegated) =================
  document.addEventListener('click', (e) => {
    const btn = e.target.closest('[data-act]'); if (!btn) return;
    const row = btn.closest('[data-id]'), id = Number(row.dataset.id), act = btn.dataset.act;
    if (act === 'toggle') {
      const t = db.tasks.find((x) => x.id === id);
      if (!t.isDone) {
        const r = btn.getBoundingClientRect(); burst(r.left + r.width / 2, r.top + r.height / 2); haptic(15);
        btn.classList.add('on');
        Tasks.update(id, { isDone: true });
        setTimeout(() => askSpent(t, t.dueDate < dayKey() ? dayKey() : t.dueDate), 260);
      } else {
        Tasks.update(id, { isDone: false });
        Expenses.removeForTask(id);
        toast("Vazifa qaytarildi, bog'liq xarajat o'chirildi");
        renderAll();
      }
    } else if (act === 'del-task' || act === 'del-exp') {
      row.classList.add('removing');
      setTimeout(() => { act === 'del-task' ? Tasks.remove(id) : Expenses.remove(id); toast("O'chirildi"); renderAll(); }, 250);
    } else if (act === 'habit') {
      const t = db.tasks.find((x) => x.id === id);
      const on = Habits.toggle(id, dayKey());
      if (on) {
        const r = btn.getBoundingClientRect(); burst(r.left + r.width / 2, r.top + r.height / 2); haptic(15);
        if (t.estimatedCost) setTimeout(() => askSpent(t, dayKey()), 260);
      } else Expenses.removeForTask(id, dayKey());
      renderHabits(on ? id : null);
    }
  });

  // ================= "How much did you spend?" =================
  let pending = null;
  function chipsHTML(selected) {
    return CATS.map((c) => `<button type="button" class="chip ${c.id === selected ? 'on' : ''}" data-cat="${c.id}" style="--c:${c.color}"><span>${icon(c.icon)}</span>${c.name}</button>`).join('');
  }
  function bindChips(box, onPick) {
    box.addEventListener('click', (e) => { const b = e.target.closest('.chip'); if (!b) return; $$('.chip', box).forEach((c) => c.classList.toggle('on', c === b)); onPick(b.dataset.cat); });
  }
  const setSheetIcon = (id) => { const c = cat(id); $('#sheetIcon').style.setProperty('--c', c.color); $('#sheetIcon').innerHTML = icon(c.icon); };
  bindChips($('#sCats'), (id) => { pending.category = id; setSheetIcon(id); });
  bindChips($('#hCats'), (id) => (habitCat = id));
  function askSpent(task, date) {
    pending = { task, date, category: task.category || 'other' };
    setSheetIcon(pending.category);
    $('#sheetTask').textContent = `"${task.title}" bajarildi`;
    $('#sAmount').value = task.estimatedCost ? fmt(task.estimatedCost) : '';
    $('#sErr').textContent = '';
    $('#sCats').innerHTML = chipsHTML(pending.category);
    $('#sheet').classList.remove('hidden');
    setTimeout(() => $('#sAmount').focus(), 350);
  }
  function closeSheet() {
    const s = $('#spendForm'); s.classList.add('closing');
    setTimeout(() => { s.classList.remove('closing'); $('#sheet').classList.add('hidden'); pending = null; renderAll(); }, 280);
  }
  $('#spendForm').addEventListener('submit', (e) => {
    e.preventDefault();
    const amount = parseAmount($('#sAmount').value);
    if (!amount || amount <= 0) { $('#sErr').textContent = "Summani kiriting yoki \"Xarajat yo'q\" ni bosing"; $('#sAmount').animate([{ transform: 'translateX(-6px)' }, { transform: 'translateX(6px)' }, { transform: 'none' }], 300); return; }
    Expenses.add({ amount, category: pending.category, date: pending.date, note: pending.task.title, taskId: pending.task.id });
    toast(`${som(amount)} "${cat(pending.category).name}" ga yozildi`);
    closeSheet();
  });
  $('#sSkip').onclick = closeSheet;
  $('#sheet').addEventListener('click', (e) => { if (e.target.id === 'sheet') closeSheet(); });
  $('#sAmount').addEventListener('input', moneyMask);
  function moneyMask(e) { const v = parseAmount(e.target.value); e.target.value = isNaN(v) ? '' : fmt(v); }

  // ================= 4 · ADD (task / expense) =================
  let kind = 'task', formCat = 'food', formDate = dayKey();
  // field order differs per kind, so the form reads like a question list
  const ORDER = {
    task: ['fTitleWrap', 'fDateWrap', 'fCatWrap', 'fAmountWrap', 'fRepeatWrap'],
    expense: ['fAmountWrap', 'fCatWrap', 'fDateWrap', 'fNoteWrap'],
  };
  $('#quickAmounts').innerHTML = [10000, 25000, 50000, 100000].map((v) => `<button type="button" class="q" data-amt="${v}">${fmt(v)}</button>`).join('');
  $('#fCats').innerHTML = chipsHTML(formCat);
  bindChips($('#fCats'), (id) => { formCat = id; updateSummary(); });

  function setKind(k) {
    kind = k;
    $$('#kinds .kind').forEach((b) => b.classList.toggle('on', b.dataset.kind === k));
    $$('#formCard > *').forEach((el) => {
      const i = ORDER[k].indexOf(el.id);
      el.classList.toggle('hide-kind', i < 0); el.style.order = i;
    });
    $$('#quickDates [data-for-kind]').forEach((b) => b.classList.toggle('hide-kind', b.dataset.forKind !== k));
    $('#stepTwo').textContent = k === 'task' ? 'Vazifa haqida' : 'Xarajat haqida';
    $('#fAmountLabel').innerHTML = k === 'task' ? 'Taxminiy narx <i>(ixtiyoriy)</i>' : 'Qancha sarfladingiz?';
    $('#fAmountHelp').textContent = k === 'task' ? 'Bajarganingizda aniq summani so\'raymiz.' : 'Majburiy maydon.';
    $('#fCatLabel').textContent = k === 'task' ? 'Kategoriya' : 'Nimaga sarfladingiz?';
    $('#fSubmit').textContent = k === 'task' ? 'Vazifani saqlash' : 'Xarajatni saqlash';
    if (k === 'expense' && formDate > dayKey()) setFormDate(dayKey());
    clearErrors(); updateSummary();
  }
  function setFormDate(k) {
    formDate = k; $('#fDate').value = k;
    const diff = Math.round((fromKey(k) - fromKey(dayKey())) / 864e5);
    let matched = false;
    $$('#quickDates .q').forEach((b) => {
      const on = b.dataset.d !== undefined && Number(b.dataset.d) === diff && !b.classList.contains('hide-kind');
      if (on) matched = true; b.classList.toggle('on', on);
    });
    $('.q-date').classList.toggle('on', !matched);
    $('#fDateText').textContent = matched ? 'Boshqa sana' : niceDate(k);
    updateSummary();
  }
  function updateSummary() {
    const amount = parseAmount($('#fAmount').value);
    const parts = [kind === 'task' ? 'Vazifa' : 'Xarajat', niceDate(formDate), cat(formCat).name];
    if (amount) parts.push(kind === 'task' ? `~${som(amount)}` : som(amount));
    if (kind === 'task' && $('#fRepeat').checked) parts.push('har kuni');
    $('#fSummary').innerHTML = parts.map((p, i) => (i === 0 ? `<b>${p}</b>` : esc(p))).join(' · ');
  }
  function clearErrors() { $$('.field', $('#addForm')).forEach((f) => { f.classList.remove('invalid'); const er = $('.err', f); if (er) er.textContent = ''; }); }
  function fieldError(input, msg) { const f = input.closest('.field'); f.classList.remove('invalid'); void f.offsetWidth; f.classList.add('invalid'); $('.err', f).textContent = msg; }
  function resetForm() { $('#addForm').reset(); formCat = 'food'; $('#fCats').innerHTML = chipsHTML(formCat); setFormDate(dayKey()); clearErrors(); }
  function renderAdd() { updateSummary(); }

  $('#kinds').onclick = (e) => { const b = e.target.closest('.kind'); if (b) setKind(b.dataset.kind); };
  $('#quickDates').onclick = (e) => { const b = e.target.closest('.q[data-d]'); if (b) setFormDate(addDays(dayKey(), Number(b.dataset.d))); };
  $('#fDate').addEventListener('change', (e) => { if (e.target.value) setFormDate(e.target.value); });
  $('#quickAmounts').onclick = (e) => { const b = e.target.closest('[data-amt]'); if (!b) return; $('#fAmount').value = fmt(Number(b.dataset.amt)); $('#fAmount').dispatchEvent(new Event('input')); };
  $('#fAmount').addEventListener('input', (e) => { moneyMask(e); const v = parseAmount(e.target.value); $$('#quickAmounts .q').forEach((b) => b.classList.toggle('on', Number(b.dataset.amt) === v)); });
  $$('#addForm input').forEach((i) => i.addEventListener('input', () => { const f = i.closest('.field'); if (f) { f.classList.remove('invalid'); const er = $('.err', f); if (er) er.textContent = ''; } updateSummary(); }));
  $('#fRepeat').addEventListener('change', updateSummary);
  setKind('task'); setFormDate(dayKey());

  $('#addForm').addEventListener('submit', (e) => {
    e.preventDefault(); clearErrors();
    const title = $('#fTitle').value.trim(), raw = $('#fAmount').value.trim(), amount = parseAmount(raw);
    let ok = true;
    if (kind === 'task' && title.length < 2) { fieldError($('#fTitle'), 'Nima qilishingizni yozing (kamida 2 ta harf)'); ok = false; }
    if (kind === 'expense' && (!raw || !amount)) { fieldError($('#fAmount'), "Summa bo'sh bo'lishi mumkin emas"); ok = false; }
    if (raw && amount > 1e10) { fieldError($('#fAmount'), 'Summa juda katta'); ok = false; }
    if (kind === 'expense' && formDate > dayKey()) { fieldError($('#fDate'), "Kelajakdagi sanaga xarajat yozib bo'lmaydi"); ok = false; }
    if (!ok) { haptic(30); return; }

    if (kind === 'task') {
      const rep = $('#fRepeat').checked;
      Tasks.add({ title, dueDate: formDate, estimatedCost: amount || null, category: formCat, isRepeating: rep });
      toast(rep ? "Odat qo'shildi" : "Vazifa qo'shildi");
      if (!rep) selDay = calAnchor = formDate;
      resetForm(); setKind('task');
      go(rep ? 3 : 0);
    } else {
      Expenses.add({ amount, category: formCat, date: formDate, note: $('#fNote').value.trim() });
      toast(`${som(amount)} xarajat yozildi`);
      const d = fromKey(formDate); monthCursor.setFullYear(d.getFullYear(), d.getMonth(), 1);
      resetForm(); setKind('expense');
      go(1);
    }
  });

  // ================= REMINDERS (bonus) =================
  const bell = $('#bellBtn');
  const syncBell = () => bell.classList.toggle('on', !!db.reminders);
  syncBell();
  bell.onclick = async () => {
    if (!('Notification' in window)) return toast("Brauzer bildirishnomani qo'llamaydi");
    if (db.reminders) { db.reminders = false; save(); syncBell(); return toast("Eslatmalar o'chirildi"); }
    const p = await Notification.requestPermission();
    if (p !== 'granted') return toast('Ruxsat berilmadi');
    db.reminders = true; save(); syncBell();
    toast('Har kuni 20:00 da eslatiladi');
    notify('DayWise', 'Eslatmalar yoqildi. Bajarilmagan vazifalarni kechqurun eslataman.');
  };
  function notify(title, body) { try { new Notification(title, { body, icon: 'logo.svg' }); } catch (_) { /* some mobile browsers need a service worker */ } }
  setInterval(() => {
    if (!db.reminders || !('Notification' in window) || Notification.permission !== 'granted') return;
    const now = new Date(), k = dayKey();
    if (now.getHours() >= 20 && db.lastReminder !== k) {
      const left = db.tasks.filter((t) => !t.isRepeating && !t.isDone && t.dueDate <= k).length;
      db.lastReminder = k; save();
      if (left) notify('DayWise', `Bugun ${left} ta vazifa bajarilmagan. Ko'rib chiqing!`);
    }
  }, 60000);
})();
