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
  const fillIcons = (root = document) => $$('[data-icon]', root).forEach((el) => { if (!el.firstChild) el.innerHTML = icon(el.dataset.icon); });

  const CATS = [
    { id: 'food', name: 'Oziq-ovqat', icon: 'food', color: '#22b07d' },
    { id: 'transport', name: 'Transport', icon: 'taxi', color: '#3b82f6' },
    { id: 'home', name: 'Uy', icon: 'home', color: '#f59e0b' },
    { id: 'fun', name: "Ko'ngilochar", icon: 'fun', color: '#ec4899' },
    { id: 'health', name: "Sog'liq", icon: 'health', color: '#ef4462' },
    { id: 'study', name: "Ta'lim", icon: 'study', color: '#8b5cf6' },
    { id: 'other', name: 'Boshqa', icon: 'other', color: '#64748b' },
  ];
  const cat = (id) => CATS.find((c) => c.id === id) || CATS[CATS.length - 1];

  // ---------- storage (tables: tasks, expenses, habitLogs) ----------
  const KEY = 'daywise-v1';
  const db = Object.assign({ tasks: [], expenses: [], habitLogs: [], seq: 1, onboarded: false, reminders: false }, JSON.parse(localStorage.getItem(KEY) || '{}'));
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

  // first launch: a little demo data so the screens aren't empty
  if (!db.tasks.length && !db.expenses.length && !localStorage.getItem(KEY)) {
    const t = dayKey();
    Tasks.add({ title: 'Oziq-ovqat xarid qilish', dueDate: t, estimatedCost: 80000, category: 'food' });
    Tasks.add({ title: 'Sport zalga borish', dueDate: t, category: 'health' });
    Tasks.add({ title: "Kurs to'lovi", dueDate: addDays(t, 2), estimatedCost: 300000, category: 'study' });
    Expenses.add({ amount: 25000, category: 'transport', date: t, note: 'Taksi' });
    Expenses.add({ amount: 45000, category: 'fun', date: addDays(t, -3), note: 'Kino' });
    const h = Tasks.add({ title: "20 daqiqa kitob o'qish", dueDate: t, category: 'study', isRepeating: true });
    [-1, -2, -3].forEach((n) => Habits.toggle(h.id, addDays(t, n)));
  }

  // ---------- toast & confetti ----------
  let toastTimer;
  const toast = (msg) => {
    const el = $('#toast'); el.textContent = msg; el.classList.add('show');
    clearTimeout(toastTimer); toastTimer = setTimeout(() => el.classList.remove('show'), 2200);
  };
  const burst = (x, y) => {
    const colors = ['#6d5bff', '#22c3a6', '#ffd166', '#ff5f8f'];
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
    setTimeout(() => { $('#splash').remove(); db.onboarded ? openApp() : openOnboarding(); }, 450);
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
      setTimeout(() => { ob.remove(); openApp(); }, 380);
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

  // ================= APP / NAV =================
  let tab = 0;
  function openApp() {
    $('#app').classList.remove('hidden');
    renderAll();
    setTab(0, true);
    placeBubble(0);
  }

  const screens = $$('.screen');
  const navItems = $$('.nav-item');
  function setTab(i, silent) {
    if (i === tab && !silent) return;
    const prev = tab; tab = i;
    screens.forEach((s, j) => {
      s.classList.toggle('active', j === i);
      s.classList.toggle('left', j < i);
    });
    navItems.forEach((n, j) => n.classList.toggle('on', j === i));
    if (!silent && prev !== i) haptic();
    if (i === 2) renderExpenses();
    if (i === 3) renderHabits();
    if (i === 0) renderToday();
  }

  // ----- draggable glass bar -----
  const nav = $('#nav'), bubble = $('#bubble');
  const geo = () => { const r = nav.getBoundingClientRect(); const inner = r.width - 12; return { left: r.left + 6, w: inner / 4 }; };
  const placeBubble = (i) => { bubble.style.transform = `translateX(${i * geo().w}px)`; };
  let drag = null;
  nav.addEventListener('pointerdown', (e) => {
    const g = geo();
    drag = { startX: e.clientX, moved: false, g, offset: e.clientX - (g.left + tab * g.w) };
    nav.setPointerCapture(e.pointerId);
  });
  nav.addEventListener('pointermove', (e) => {
    if (!drag) return;
    if (!drag.moved && Math.abs(e.clientX - drag.startX) < 6) return;
    const { g } = drag;
    if (!drag.moved) {
      drag.moved = true; nav.classList.add('dragging');
      // grab the bubble where the finger is: center it under the finger if pressed off-bubble
      if (drag.offset < 0 || drag.offset > g.w) drag.offset = g.w / 2;
    }
    const x = Math.max(0, Math.min(g.w * 3, e.clientX - g.left - drag.offset));
    bubble.style.transform = `translateX(${x}px)`;
    const idx = Math.round(x / g.w); // the section under the bubble becomes active live
    if (idx !== tab) setTab(idx);
  });
  const endDrag = (e) => {
    if (!drag) return;
    const { g, moved } = drag; drag = null;
    nav.classList.remove('dragging');
    if (!moved) { // simple tap
      const idx = Math.max(0, Math.min(3, Math.floor((e.clientX - g.left) / g.w)));
      setTab(idx);
    }
    placeBubble(tab);
  };
  nav.addEventListener('pointerup', endDrag);
  nav.addEventListener('pointercancel', endDrag);
  window.addEventListener('resize', () => placeBubble(tab));

  // ================= TODAY =================
  function taskRow(t, opts = {}) {
    const c = cat(t.category), late = !t.isDone && t.dueDate < dayKey();
    const spent = db.expenses.filter((e) => e.taskId === t.id).reduce((s, e) => s + e.amount, 0);
    const amt = t.isDone ? (spent ? `<span class="row-amt">${fmt(spent)}</span>` : '')
      : t.estimatedCost ? `<span class="row-amt muted">~${fmt(t.estimatedCost)}</span>` : '';
    return `<li class="row ${t.isDone ? 'done' : ''}" data-id="${t.id}">
      ${opts.noCheck ? '' : `<button class="check ${t.isDone ? 'on' : ''}" data-act="toggle" aria-label="Bajarildi"><span>${icon('check')}</span></button>`}
      <span class="cat-ic" style="--c:${c.color}">${icon(c.icon)}</span>
      <div class="row-main"><b>${esc(t.title)}</b><small class="${late ? 'badge-late' : ''}">${late ? 'Kechikkan · ' : ''}${t.isDone ? 'Bajarildi' : niceDate(t.dueDate)} · ${c.name}</small></div>
      ${amt}
      <button class="del" data-act="del-task" aria-label="O'chirish">${icon('trash')}</button>
    </li>`;
  }
  function expenseRow(e) {
    const c = cat(e.category), task = e.taskId && db.tasks.find((t) => t.id === e.taskId);
    const label = e.note || (task ? task.title : c.name);
    return `<li class="row" data-id="${e.id}">
      <span class="cat-ic" style="--c:${c.color}">${icon(c.icon)}</span>
      <div class="row-main"><b>${esc(label)}</b><small>${niceDate(e.date)}${task ? ' · vazifadan' : ''} · ${c.name}</small></div>
      <span class="row-amt">−${fmt(e.amount)}</span>
      <button class="del" data-act="del-exp" aria-label="O'chirish">${icon('trash')}</button>
    </li>`;
  }
  const empty = (ic, text) => `<li class="empty"><span class="e-ic">${icon(ic)}</span>${text}</li>`;

  // ----- greeting + clock, read from the device's own time -----
  const DAYPARTS = [
    { from: 5, to: 11, text: 'Xayrli tong', icon: 'sunrise', g: 'linear-gradient(135deg,#ffb86b,#ff7a8a)' },
    { from: 11, to: 17, text: 'Xayrli kun', icon: 'sun', g: 'linear-gradient(135deg,#ffcf5a,#ff9f43)' },
    { from: 17, to: 22, text: 'Xayrli kech', icon: 'sunset', g: 'linear-gradient(135deg,#ff8a65,#8f6bff)' },
    { from: 22, to: 29, text: 'Xayrli tun', icon: 'moon', g: 'linear-gradient(135deg,#4c4bb8,#1e1b4b)' },
  ];
  let lastPart = null, lastDay = dayKey();
  function tickClock() {
    const now = new Date(), h = now.getHours(), hh = h < 5 ? h + 24 : h;
    $('#clock').textContent = `${pad(h)}:${pad(now.getMinutes())}`;
    $('#todayDate').textContent = `${WEEK[now.getDay()]}, ${now.getDate()}-${MONTHS[now.getMonth()]}`;
    const part = DAYPARTS.find((p) => hh >= p.from && hh < p.to);
    if (part !== lastPart) {
      lastPart = part;
      $('#greeting').textContent = part.text;
      const gi = $('#greetIcon'); gi.innerHTML = icon(part.icon); gi.style.setProperty('--tg', part.g);
    }
    if (dayKey() !== lastDay) { // midnight passed while the app was open
      if (selDay === lastDay) selDay = dayKey();
      lastDay = dayKey(); renderAll();
    }
  }
  tickClock(); setInterval(tickClock, 1000);

  // ----- calendar -----
  const WEEK_MON = ['Du', 'Se', 'Ch', 'Pa', 'Ju', 'Sh', 'Ya'];
  let selDay = dayKey(), calOpen = false, calAnchor = dayKey(); // anchor = any day inside the shown week / month
  $('#calNames').innerHTML = WEEK_MON.map((d) => `<span>${d}</span>`).join('');
  const mondayOf = (k) => { const d = fromKey(k), w = (d.getDay() + 6) % 7; return addDays(k, -w); };
  function renderCalendar() {
    const a = fromKey(calAnchor);
    $('#calLabel').textContent = `${MONTHS[a.getMonth()]} ${a.getFullYear()}`;
    $('#cal').classList.toggle('open', calOpen);
    $('#calToggle').setAttribute('aria-expanded', calOpen);
    let start, count;
    if (calOpen) { start = mondayOf(`${a.getFullYear()}-${pad(a.getMonth() + 1)}-01`); count = 42; }
    else { start = mondayOf(calAnchor); count = 7; }
    const t = dayKey(), month = a.getMonth();
    let html = '';
    for (let i = 0; i < count; i++) {
      const k = addDays(start, i), d = fromKey(k);
      if (calOpen && i === 35 && d.getMonth() !== month) break; // 5 rows are enough
      const tasks = db.tasks.filter((x) => !x.isRepeating && x.dueDate === k);
      const dot = tasks.length ? `<span class="dot ${tasks.every((x) => x.isDone) ? 'all-done' : ''}"></span>` : '';
      const cls = [k === t && 'today', k === selDay && 'sel', calOpen && d.getMonth() !== month && 'muted'].filter(Boolean).join(' ');
      html += `<button class="cal-day ${cls}" data-day="${k}">${d.getDate()}${dot}</button>`;
    }
    const grid = $('#calGrid'), before = grid.offsetHeight;
    grid.innerHTML = html;
    const after = grid.scrollHeight;
    if (before && before !== after) { grid.style.height = before + 'px'; requestAnimationFrame(() => (grid.style.height = after + 'px')); }
    else grid.style.height = '';
  }
  $('#calGrid').addEventListener('transitionend', (e) => { if (e.propertyName === 'height') e.currentTarget.style.height = ''; });
  $('#calGrid').onclick = (e) => {
    const b = e.target.closest('.cal-day'); if (!b) return;
    selDay = b.dataset.day; calAnchor = selDay; haptic();
    renderToday();
  };
  $('#calToggle').onclick = () => { calOpen = !calOpen; calAnchor = selDay; renderCalendar(); };
  const shiftCal = (dir) => {
    if (calOpen) { const a = fromKey(calAnchor); a.setDate(1); a.setMonth(a.getMonth() + dir); calAnchor = dayKey(a); }
    else calAnchor = addDays(calAnchor, 7 * dir);
    renderCalendar();
  };
  $('#calPrev').onclick = () => shiftCal(-1);
  $('#calNext').onclick = () => shiftCal(1);
  $('#addForDay').onclick = () => { setKind('task'); $('#fDate').value = selDay; setTab(1); placeBubble(1); };

  function renderToday() {
    const t = dayKey(), now = new Date();
    const monthPrefix = t.slice(0, 7);
    const monthSpent = db.expenses.filter((e) => e.date.startsWith(monthPrefix)).reduce((s, e) => s + e.amount, 0);
    const spentToday = db.expenses.filter((e) => e.date === t).reduce((s, e) => s + e.amount, 0);
    $('#heroMonth').textContent = `${MONTHS[now.getMonth()][0].toUpperCase() + MONTHS[now.getMonth()].slice(1)} oyida sarflandi`;
    animateNumber($('#monthSpent'), monthSpent, fmt);
    $('#spentToday').textContent = som(spentToday);

    const todays = db.tasks.filter((x) => !x.isRepeating && (x.dueDate === t || (x.dueDate < t && !x.isDone)));
    $('#tasksDone').textContent = `${todays.filter((x) => x.isDone).length} / ${todays.length}`;

    // tasks of the selected calendar day (today also shows overdue ones)
    const list = db.tasks.filter((x) => !x.isRepeating && (x.dueDate === selDay || (selDay === t && x.dueDate < t && !x.isDone)))
      .sort((a, b) => a.isDone - b.isDone || a.dueDate.localeCompare(b.dueDate));
    $('#dayTitle').textContent = selDay === t ? 'Bugungi vazifalar' : `${niceDate(selDay)} vazifalari`;
    $('#todayTasks').innerHTML = list.length ? list.map((x) => taskRow(x)).join('') : empty('calendar', "Bu kunga vazifa yo'q");
    renderCalendar();
  }

  const shown = new WeakMap();
  function animateNumber(el, to, f) {
    const from = shown.get(el) || 0; shown.set(el, to);
    const t0 = performance.now(), dur = 700;
    const step = (now) => { const p = Math.min(1, (now - t0) / dur), e = 1 - Math.pow(1 - p, 3); el.textContent = f(from + (to - from) * e); if (p < 1) requestAnimationFrame(step); };
    requestAnimationFrame(step);
  }

  // list actions (delegated)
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
        Expenses.removeForTask(id); // un-checking removes the logged expense
        toast('Vazifa qaytarildi, bog\'liq xarajat o\'chirildi');
        renderAll();
      }
    } else if (act === 'del-task' || act === 'del-exp') {
      row.classList.add('removing');
      setTimeout(() => {
        act === 'del-task' ? Tasks.remove(id) : Expenses.remove(id);
        toast("O'chirildi"); renderAll();
      }, 250);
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
    box.onclick = (e) => { const b = e.target.closest('.chip'); if (!b) return; $$('.chip', box).forEach((c) => c.classList.toggle('on', c === b)); onPick(b.dataset.cat); };
  }
  function askSpent(task, date) {
    pending = { task, date, category: task.category || 'other' };
    const c = cat(pending.category);
    $('#sheetIcon').style.setProperty('--c', c.color); $('#sheetIcon').innerHTML = icon(c.icon);
    $('#sheetTask').textContent = `"${task.title}" bajarildi`;
    $('#sAmount').value = task.estimatedCost ? fmt(task.estimatedCost) : '';
    $('#sErr').textContent = '';
    $('#sCats').innerHTML = chipsHTML(pending.category);
    bindChips($('#sCats'), (id) => { pending.category = id; const cc = cat(id); $('#sheetIcon').style.setProperty('--c', cc.color); $('#sheetIcon').innerHTML = icon(cc.icon); });
    $('#sheet').classList.remove('hidden');
    setTimeout(() => $('#sAmount').focus(), 350);
  }
  function closeSheet() {
    const s = $('.sheet'); s.classList.add('closing');
    setTimeout(() => { s.classList.remove('closing'); $('#sheet').classList.add('hidden'); pending = null; renderAll(); }, 280);
  }
  $('#spendForm').addEventListener('submit', (e) => {
    e.preventDefault();
    const amount = parseAmount($('#sAmount').value);
    if (!amount || amount <= 0) { $('#sErr').textContent = "Summani kiriting (0 dan katta bo'lsin) yoki \"Xarajat yo'q\" ni bosing"; $('#sAmount').animate([{ transform: 'translateX(-6px)' }, { transform: 'translateX(6px)' }, { transform: 'none' }], 300); return; }
    Expenses.add({ amount, category: pending.category, date: pending.date, note: pending.task.title, taskId: pending.task.id });
    toast(`${som(amount)} "${cat(pending.category).name}" ga yozildi`);
    closeSheet();
  });
  $('#sSkip').onclick = closeSheet;
  $('#sheet').addEventListener('click', (e) => { if (e.target.id === 'sheet') closeSheet(); });
  $('#sAmount').addEventListener('input', moneyMask);

  // ================= ADD (task / expense) =================
  let kind = 'task', formCat = 'food';
  function moneyMask(e) { const v = parseAmount(e.target.value); e.target.value = isNaN(v) ? '' : fmt(v); }
  function setKind(k) {
    kind = k;
    $('#addSegment').classList.toggle('expense', k === 'expense');
    $$('#addSegment button').forEach((b) => b.classList.toggle('on', b.dataset.kind === k));
    $$('[data-for]', $('#addForm')).forEach((el) => el.classList.toggle('hide-kind', el.dataset.for !== k));
    $('#fAmountLabel').innerHTML = k === 'task' ? 'Taxminiy narx <i>(ixtiyoriy)</i>' : 'Summa';
    $('#fSubmit').textContent = k === 'task' ? 'Vazifani saqlash' : 'Xarajatni saqlash';
    clearErrors();
  }
  function clearErrors() { $$('.field', $('#addForm')).forEach((f) => { f.classList.remove('invalid'); const er = $('.err', f); if (er) er.textContent = ''; }); }
  function fieldError(input, msg) { const f = input.closest('.field'); f.classList.remove('invalid'); void f.offsetWidth; f.classList.add('invalid'); $('.err', f).textContent = msg; }
  function resetForm() { $('#addForm').reset(); $('#fDate').value = dayKey(); formCat = 'food'; $('#fCats').innerHTML = chipsHTML(formCat); clearErrors(); }

  $('#addSegment').onclick = (e) => { const b = e.target.closest('button'); if (b) setKind(b.dataset.kind); };
  $('#fAmount').addEventListener('input', moneyMask);
  $$('#addForm input').forEach((i) => i.addEventListener('input', () => { const f = i.closest('.field'); if (f) { f.classList.remove('invalid'); const er = $('.err', f); if (er) er.textContent = ''; } }));
  $('#fCats').innerHTML = chipsHTML(formCat);
  bindChips($('#fCats'), (id) => (formCat = id));
  $('#fDate').value = dayKey();
  $$('[data-goto-add]').forEach((b) => (b.onclick = () => { setKind(b.dataset.gotoAdd); setTab(1); placeBubble(1); }));

  $('#addForm').addEventListener('submit', (e) => {
    e.preventDefault(); clearErrors();
    const title = $('#fTitle').value.trim(), raw = $('#fAmount').value.trim(), amount = parseAmount(raw), date = $('#fDate').value;
    let ok = true;
    if (kind === 'task' && title.length < 2) { fieldError($('#fTitle'), "Nomini yozing (kamida 2 ta harf)"); ok = false; }
    if (kind === 'expense' && (!raw || !amount)) { fieldError($('#fAmount'), "Summa bo'sh bo'lishi mumkin emas"); ok = false; }
    if (raw && amount > 1e10) { fieldError($('#fAmount'), 'Summa juda katta'); ok = false; }
    if (!date) { fieldError($('#fDate'), 'Sanani tanlang'); ok = false; }
    if (!ok) { haptic(30); return; }

    if (kind === 'task') {
      const rep = $('#fRepeat').checked;
      Tasks.add({ title, dueDate: date, estimatedCost: amount || null, category: formCat, isRepeating: rep });
      toast(rep ? 'Odat qo\'shildi' : 'Vazifa qo\'shildi');
      resetForm(); setKind('task');
      const to = rep ? 3 : 0; setTab(to); placeBubble(to);
    } else {
      Expenses.add({ amount, category: formCat, date, note: $('#fNote').value.trim() });
      toast(`${som(amount)} xarajat yozildi`);
      resetForm(); setKind('expense');
      setTab(2); placeBubble(2);
    }
    renderAll();
  });

  // ================= EXPENSES =================
  let monthCursor = new Date(); monthCursor.setDate(1);
  $('#mPrev').onclick = () => { monthCursor.setMonth(monthCursor.getMonth() - 1); renderExpenses(); };
  $('#mNext').onclick = () => { monthCursor.setMonth(monthCursor.getMonth() + 1); renderExpenses(); };

  function renderExpenses() {
    const prefix = `${monthCursor.getFullYear()}-${pad(monthCursor.getMonth() + 1)}`;
    $('#mLabel').textContent = `${MONTHS[monthCursor.getMonth()]} ${monthCursor.getFullYear()}`;
    const list = db.expenses.filter((e) => e.date.startsWith(prefix));
    const total = list.reduce((s, e) => s + e.amount, 0);
    const groups = CATS.map((c) => ({ c, items: list.filter((e) => e.category === c.id).sort((a, b) => b.date.localeCompare(a.date) || b.id - a.id) }))
      .map((g) => ({ ...g, sum: g.items.reduce((s, e) => s + e.amount, 0) }))
      .filter((g) => g.sum > 0).sort((a, b) => b.sum - a.sum);

    $('#mTotal').textContent = total >= 1e6 ? `${(total / 1e6).toFixed(1).replace('.0', '')} mln` : fmt(total);

    // donut (pie bonus)
    const C = 2 * Math.PI * 46; let off = 0;
    let svg = `<circle cx="60" cy="60" r="46" stroke="rgba(20,22,43,.06)"/>`;
    groups.forEach((g) => {
      const len = (g.sum / total) * C, gap = groups.length > 1 ? 2 : 0;
      svg += `<circle cx="60" cy="60" r="46" stroke="${g.c.color}" stroke-dasharray="0 ${C}" stroke-dashoffset="${-off}" data-len="${Math.max(0, len - gap)}" stroke-linecap="butt"/>`;
      off += len;
    });
    $('#donut').innerHTML = svg;
    requestAnimationFrame(() => requestAnimationFrame(() => $$('#donut circle[data-len]').forEach((c) => c.setAttribute('stroke-dasharray', `${c.dataset.len} ${C}`))));

    $('#legend').innerHTML = groups.length
      ? groups.slice(0, 5).map((g) => `<li style="--c:${g.c.color}"><i></i><span>${g.c.name}</span>${Math.round((g.sum / total) * 100)}%</li>`).join('')
      : `<li><span>Bu oyda xarajat yo'q</span></li>`;

    $('#catGroups').innerHTML = groups.map((g) => `
      <div class="group">
        <div class="group-head"><span class="cat-ic" style="--c:${g.c.color}">${icon(g.c.icon)}</span><b>${g.c.name}<small>${g.items.length} ta</small></b><em>${som(g.sum)}</em></div>
        <div class="bar" style="--c:${g.c.color}"><i data-w="${(g.sum / total) * 100}"></i></div>
        <ul class="list">${g.items.map(expenseRow).join('')}</ul>
      </div>`).join('') || `<ul class="list" style="margin-top:18px">${empty('wallet', "Xarajat qo'shish uchun pastdagi «Qo'shish» bo'limiga o'ting")}</ul>`;
    requestAnimationFrame(() => requestAnimationFrame(() => $$('.bar i').forEach((b) => (b.style.width = b.dataset.w + '%'))));
  }

  // ================= HABITS =================
  function renderHabits(bumpId) {
    const t = dayKey(), habits = db.tasks.filter((x) => x.isRepeating);
    $('#habitList').innerHTML = habits.length ? habits.map((h) => {
      const c = cat(h.category), s = Habits.streak(h.id), doneToday = Habits.doneOn(h.id, t);
      const days = [...Array(7)].map((_, i) => { const k = addDays(t, i - 6); return `<i class="${Habits.doneOn(h.id, k) ? 'on' : ''} ${k === t ? 'today' : ''}">${WEEK_SHORT[fromKey(k).getDay()]}</i>`; }).join('');
      return `<li class="row habit" data-id="${h.id}">
        <button class="check ${doneToday ? 'on' : ''}" data-act="habit" aria-label="Bugun bajarildi"><span>${icon('check')}</span></button>
        <div class="row-main"><b>${esc(h.title)}</b><small>${c.name}${h.estimatedCost ? ' · ~' + fmt(h.estimatedCost) + " so'm" : ''}</small></div>
        <span class="streak ${s ? '' : 'zero'} ${bumpId === h.id ? 'bump' : ''}"><span>${icon('flame')}</span>${s}</span>
        <button class="del" data-act="del-task" aria-label="O'chirish">${icon('trash')}</button>
        <div class="days">${days}</div>
      </li>`;
    }).join('') : empty('flame', "Hali odat yo'q. Yuqoridan qo'shing!");
  }
  $('#habitQuick').addEventListener('submit', (e) => {
    e.preventDefault();
    const v = $('#hTitle').value.trim();
    if (v.length < 2) { $('#hErr').textContent = 'Odat nomini yozing (kamida 2 ta harf)'; haptic(30); return; }
    $('#hErr').textContent = '';
    Tasks.add({ title: v, dueDate: dayKey(), category: 'other', isRepeating: true });
    $('#hTitle').value = ''; toast("Odat qo'shildi"); renderHabits();
  });
  $('#hTitle').addEventListener('input', () => ($('#hErr').textContent = ''));

  function renderAll() { renderToday(); renderExpenses(); renderHabits(); }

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
    notify('DayWise', 'Eslatmalar yoqildi! Bajarilmagan vazifalarni kechqurun eslataman.');
  };
  function notify(title, body) { try { new Notification(title, { body, icon: 'logo.svg' }); } catch (_) { /* some mobile browsers need a service worker */ } }
  setInterval(() => {
    if (!db.reminders || Notification.permission !== 'granted') return;
    const now = new Date(), k = dayKey();
    if (now.getHours() >= 20 && db.lastReminder !== k) {
      const left = db.tasks.filter((t) => !t.isRepeating && !t.isDone && t.dueDate <= k).length;
      db.lastReminder = k; save();
      if (left) notify('DayWise', `Bugun ${left} ta vazifa bajarilmagan. Ko'rib chiqing!`);
    }
  }, 60000);
})();
