/* 红旗LINK · 2.5D 全角度：360 帧桌面全角度（每 1°），左右滑动旋转
   支持按实车状态（车门/尾门开启）切换到对应开启状态图，此时锁定视角，关闭后回到帧序列 */
(function () {
  var N = 360, STEP = 1;
  var FRAMES = [];
  for (var i = 0; i < N; i++) FRAMES.push('car360/h' + String(i * STEP).padStart(3, '0') + '.jpg');
  var idx = 0, el = null, drag = null, ready = false, cache = {}, cacheOrder = [];
  var stateImg = null;
  function pre(src) {
    if (!src || cache[src]) return;
    var im = new Image(); im.src = src;
    cache[src] = im; cacheOrder.push(src);
    if (cacheOrder.length > 32) { var old = cacheOrder.shift(); delete cache[old]; }
  }
  function warm(i) {
    for (var d = -6; d <= 6; d++) pre(FRAMES[((i + d) % N + N) % N]);
  }
  function isActive() {
    return !!(el && el.classList.contains('car-360') && !el.classList.contains('hidden'));
  }
  /* 原位覆盖式切换：同一元素同尺寸同位置，淡出换图后淡入，不重排、不跳动 */
  var fadeT = null;
  function swap(src) {
    if (!el) return;
    if (el.getAttribute('src') === src) { el.classList.remove('st-fading'); return; }
    pre(src);
    if (fadeT) { clearTimeout(fadeT); fadeT = null; }
    el.classList.add('st-fading');
    fadeT = setTimeout(function () {
      fadeT = null;
      el.setAttribute('src', src);
      requestAnimationFrame(function () { el.classList.remove('st-fading'); });
    }, 120);
  }
  function show(i) {
    if (!isActive()) return;
    if (stateImg) { swap(stateImg); return; }
    idx = ((i % N) + N) % N;
    if (el) {
      if (drag) {
        /* 拖动中需逐帧跟手，直接换帧不做淡入 */
        if (el.classList.contains('st-fading')) el.classList.remove('st-fading');
        if (fadeT) { clearTimeout(fadeT); fadeT = null; }
        el.setAttribute('src', FRAMES[idx]);
        warm(idx);
        return;
      }
      swap(FRAMES[idx]); warm(idx);
    }
  }
  function bind() {
    el = document.getElementById('car-static');
    if (!el || el.dataset.c2d) return;
    el.dataset.c2d = '1';
    el.setAttribute('draggable', 'false');
    el.style.touchAction = 'pan-y';
    el.style.cursor = 'grab';
    el.style.userSelect = 'none';
    el.addEventListener('pointerdown', function (e) {
      if (stateImg) return;
      drag = { x: e.clientX, start: idx, moved: false };
      try { el.setPointerCapture(e.pointerId); } catch (_) {}
      el.style.cursor = 'grabbing';
    });
    el.addEventListener('pointermove', function (e) {
      if (!drag || stateImg) return;
      var dx = e.clientX - drag.x;
      if (Math.abs(dx) > 2) drag.moved = true;
      if (drag.moved) show(drag.start - Math.round(dx / 1.5));
    });
    function end(e) {
      if (!drag) return;
      drag = null; el.style.cursor = stateImg ? 'default' : 'grab';
      try { if (e && e.pointerId != null) el.releasePointerCapture(e.pointerId); } catch (_) {}
    }
    el.addEventListener('pointerup', end);
    el.addEventListener('pointercancel', end);
    el.addEventListener('dragstart', function (e) { e.preventDefault(); });
    if (isActive()) show(0);
  }
  function setActive(on) {
    if (!el) bind();
    if (!el) return;
    if (on) {
      ready = true;
      if (!stateImg) idx = 0;
      show(idx);
    } else {
      idx = 0;
      drag = null;
      el.style.cursor = '';
      if (el.getAttribute('src') !== 'img/car_h5.png') el.setAttribute('src', 'img/car_h5.png');
    }
  }
  /* img 传 null 表示恢复正常 360 帧；angle 为该状态图对应的基准帧角度 */
  function setState(img, angle) {
    if (!el) bind();
    if (img) {
      if (typeof angle === 'number') idx = ((angle % N) + N) % N;
      stateImg = img;
      drag = null;
      if (el) { el.style.cursor = 'default'; warm(idx); }
      if (isActive()) swap(img);
    } else if (stateImg) {
      stateImg = null;
      if (el) el.style.cursor = 'grab';
      if (isActive()) show(idx);
    }
  }
  window.Car2D = {
    bind: bind,
    show: show,
    setActive: setActive,
    setState: setState,
    state: function () { return stateImg; },
    next: function () { show(idx + 1); },
    prev: function () { show(idx - 1); },
    frame: function () { return idx; }
  };
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', bind);
  else bind();
})();