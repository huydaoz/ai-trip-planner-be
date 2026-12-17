/**
 * AI Trip Planner - Motion & Animation Engine
 * Web Animations API wrapper with stagger, ripple, counter reels, chart drawing
 * Inspired by DL_SoftUI_Dashboard GlassMotion
 */

// ---- Reduced Motion Detection ----
function reduced() {
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches ||
         document.documentElement.dataset.motion === 'reduced';
}

// ---- Easing ----
const EASE = 'cubic-bezier(0.2, 0.8, 0.2, 1)';
const EASE_SPRING = 'cubic-bezier(0.34, 1.56, 0.64, 1)';

// ---- Active Animations Tracking ----
  const activeAnimations = new Set();

  function track(animation) {
    activeAnimations.add(animation);
    animation.finished.then(() => activeAnimations.delete(animation));
    return animation;
  }

  function finish() {
    activeAnimations.forEach(a => a.cancel());
    activeAnimations.clear();
  }

  // ---- Core Animation Function ----
  function animate(element, keyframes, options = {}) {
    if (reduced()) {
      // Apply end state immediately
      if (Array.isArray(keyframes)) {
        Object.assign(element.style, keyframes[keyframes.length - 1]);
      } else {
        Object.assign(element.style, keyframes);
      }
      return Promise.resolve();
    }

    const defaults = {
      duration: 200,
      easing: EASE,
      fill: 'forwards'
    };

    const animation = element.animate(keyframes, { ...defaults, ...options });
    return track(animation).finished;
  }

  // ---- Preset Animations ----

  // Popover/Dropdown entrance
  function popoverIn(element) {
    return animate(element, [
      { opacity: 0, transform: 'translateY(-6px) scale(0.96)' },
      { opacity: 1, transform: 'translateY(0) scale(1)' }
    ], { duration: 160, easing: EASE });
  }

  // Dialog entrance
  function dialogIn(element) {
    return animate(element, [
      { opacity: 0, transform: 'translateY(10px)' },
      { opacity: 1, transform: 'translateY(0)' }
    ], { duration: 200, easing: EASE_SPRING });
  }

  // Backdrop entrance
  function backdropIn(element) {
    return animate(element, [
      { opacity: 0 },
      { opacity: 1 }
    ], { duration: 120, easing: EASE });
  }

  // Toast entrance
  function toastIn(element) {
    return animate(element, [
      { opacity: 0, transform: 'translateY(10px) scale(0.97)' },
      { opacity: 1, transform: 'translateY(0) scale(1)' }
    ], { duration: 200, easing: EASE_SPRING });
  }

  // Card stagger entrance
  function mountCards(container, selector = '.card, .stat-card, .fx-card-in') {
    if (reduced()) return Promise.resolve();

    const cards = Array.from(container.querySelectorAll(selector));
    const promises = cards.map((card, index) => {
      card.style.opacity = '0';
      card.style.transform = 'translateY(20px)';
      return animate(card, [
        { opacity: 0, transform: 'translateY(20px)' },
        { opacity: 1, transform: 'translateY(0)' }
      ], {
        duration: 400,
        easing: EASE_SPRING,
        delay: index * 34
      });
    });

    return Promise.all(promises);
  }

  // Page transition
  function swapPages(outElement, inElement) {
    if (reduced()) {
      if (outElement) outElement.style.display = 'none';
      if (inElement) inElement.style.display = '';
      return Promise.resolve();
    }

    const promises = [];

    if (outElement) {
      promises.push(animate(outElement, [
        { opacity: 1, transform: 'translateX(0)' },
        { opacity: 0, transform: 'translateX(-20px)' }
      ], { duration: 120, easing: 'cubic-bezier(0.4, 0, 1, 1)' }).then(() => {
        outElement.style.display = 'none';
      }));
    }

    if (inElement) {
      inElement.style.display = '';
      promises.push(animate(inElement, [
        { opacity: 0, transform: 'translateX(20px)' },
        { opacity: 1, transform: 'translateX(0)' }
      ], { duration: 200, easing: EASE }));
    }

    return Promise.all(promises);
  }

  // Ripple effect
  function createRipple(event, element) {
    if (reduced()) return;

    const rect = element.getBoundingClientRect();
    const size = Math.max(rect.width, rect.height);
    const x = event.clientX - rect.left - size / 2;
    const y = event.clientY - rect.top - size / 2;

    const ripple = document.createElement('span');
    ripple.className = 'fx-ripple';
    ripple.style.width = ripple.style.height = `${size}px`;
    ripple.style.left = `${x}px`;
    ripple.style.top = `${y}px`;
    ripple.style.animation = 'fxRipple 480ms cubic-bezier(0, 0, 0.2, 1) forwards';

    element.appendChild(ripple);
    ripple.addEventListener('animationend', () => ripple.remove());
  }

  function attachRipple(selector = '.btn, .icon-btn, .nav-link, .dropdown-item') {
    document.addEventListener('pointerdown', (e) => {
      const target = e.target.closest(selector);
      if (target && !target.disabled) {
        createRipple(e, target);
      }
    }, { passive: true });
  }

  // Counter Reel Animation
  function counterReels(element, value) {
    if (reduced()) {
      element.textContent = value;
      return Promise.resolve();
    }

    const str = String(value);
    const digits = str.split('');
    element.innerHTML = '';

    const promises = digits.map((digit, index) => {
      const reel = document.createElement('span');
      reel.className = 'fx-counter-reel-digit';
      reel.style.display = 'inline-flex';
      reel.style.flexDirection = 'column';
      reel.style.overflow = 'hidden';

      // Create digit spans for animation
      for (let i = 0; i <= parseInt(digit); i++) {
        const span = document.createElement('span');
        span.textContent = i;
        span.style.minWidth = '0.6em';
        span.style.textAlign = 'center';
        reel.appendChild(span);
      }

      element.appendChild(reel);

      // Animate each digit
      const spans = reel.querySelectorAll('span');
      spans.forEach((span, i) => {
        span.style.transform = 'translateY(100%)';
        span.style.transition = 'transform 560ms cubic-bezier(0.34, 1.56, 0.64, 1)';
        span.style.transitionDelay = `${index * 40 + i * 20}ms`;
        requestAnimationFrame(() => {
          span.style.transform = 'translateY(0)';
        });
      });

      return new Promise(resolve => {
        const lastSpan = spans[spans.length - 1];
        lastSpan.addEventListener('transitionend', resolve, { once: true });
      });
    });

    return Promise.all(promises);
  }

  function rollNumber(element, from, to, duration = 560) {
    if (reduced()) {
      element.textContent = to;
      return Promise.resolve();
    }

    const start = performance.now();
    const diff = to - from;

    return new Promise(resolve => {
      function tick(now) {
        const progress = Math.min((now - start) / duration, 1);
        const eased = 1 - Math.pow(1 - progress, 3); // easeOutCubic
        const current = Math.round(from + diff * eased);
        element.textContent = current.toLocaleString('vi-VN');

        if (progress < 1) {
          requestAnimationFrame(tick);
        } else {
          resolve();
        }
      }
      requestAnimationFrame(tick);
    });
  }

  // Chart Drawing Animations
  function drawLineChart(svg, paths) {
    if (reduced()) return Promise.resolve();

    const promises = Array.from(paths).map((path, index) => {
      const length = path.getTotalLength();
      path.style.strokeDasharray = length;
      path.style.strokeDashoffset = length;
      path.getBoundingClientRect(); // Force reflow

      return animate(path, [
        { strokeDashoffset: length },
        { strokeDashoffset: 0 }
      ], {
        duration: 720,
        easing: 'cubic-bezier(0, 0, 0.2, 1)',
        delay: index * 100
      });
    });

    return Promise.all(promises);
  }

  function drawAreaChart(svg, areas) {
    if (reduced()) return Promise.resolve();

    return Promise.all(Array.from(areas).map((area, index) =>
      animate(area, [
        { opacity: 0 },
        { opacity: 1 }
      ], { duration: 480, easing: EASE, delay: index * 80 })
    ));
  }

  function drawDots(svg, dots) {
    if (reduced()) return Promise.resolve();

    return Promise.all(Array.from(dots).map((dot, index) =>
      animate(dot, [
        { transform: 'scale(0)', opacity: 0 },
        { transform: 'scale(1)', opacity: 1 }
      ], { duration: 180, easing: EASE_SPRING, delay: index * 30 })
    ));
  }

  function drawBars(svg, bars) {
    if (reduced()) return Promise.resolve();

    return Promise.all(Array.from(bars).map((bar, index) => {
      bar.style.transformOrigin = 'bottom';
      return animate(bar, [
        { transform: 'scaleY(0)' },
        { transform: 'scaleY(1)' }
      ], { duration: 560, easing: EASE_SPRING, delay: index * 40 });
    }));
  }

  // Staggered list animation
  function staggerIn(elements, baseDelay = 0, staggerDelay = 40) {
    if (reduced()) {
      elements.forEach(el => { el.style.opacity = ''; el.style.transform = ''; });
      return Promise.resolve();
    }

    const promises = Array.from(elements).map((el, index) => {
      el.style.opacity = '0';
      el.style.transform = 'translateY(10px)';
      return animate(el, [
        { opacity: 0, transform: 'translateY(10px)' },
        { opacity: 1, transform: 'translateY(0)' }
      ], { duration: 320, easing: EASE, delay: baseDelay + index * staggerDelay });
    });

    return Promise.all(promises);
  }

  // Slide down/up
  function slideDown(element) {
    if (reduced()) {
      element.style.maxHeight = 'none';
      element.style.opacity = '1';
      return Promise.resolve();
    }
    element.style.maxHeight = '0';
    element.style.opacity = '0';
    element.style.overflow = 'hidden';
    requestAnimationFrame(() => {
      const height = element.scrollHeight;
      return animate(element, [
        { maxHeight: '0', opacity: 0 },
        { maxHeight: `${height}px`, opacity: 1 }
      ], { duration: 200, easing: EASE }).then(() => {
        element.style.maxHeight = 'none';
      });
    });
  }

  function slideUp(element) {
    if (reduced()) {
      element.style.maxHeight = '0';
      element.style.opacity = '0';
      return Promise.resolve();
    }
    const height = element.scrollHeight;
    element.style.maxHeight = `${height}px`;
    return animate(element, [
      { maxHeight: `${height}px`, opacity: 1 },
      { maxHeight: '0', opacity: 0 }
    ], { duration: 160, easing: 'cubic-bezier(0.4, 0, 1, 1)' }).then(() => {
      element.style.maxHeight = '0';
      element.style.overflow = 'hidden';
    });
  }

  // Initialize ripple on buttons
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', attachRipple);
  } else {
    attachRipple();
  }

  // Listen for motion preference changes
  window.matchMedia('(prefers-reduced-motion: reduce)').addEventListener('change', () => {
    document.documentElement.dataset.motion = reduced() ? 'reduced' : '';
  });

  // Export
  window.Motion = {
    reduced,
    animate,
    finish,
    popoverIn,
    dialogIn,
    backdropIn,
    toastIn,
    mountCards,
    swapPages,
    createRipple,
    attachRipple,
    counterReels,
    rollNumber,
    drawLineChart,
    drawAreaChart,
    drawDots,
    drawBars,
    staggerIn,
    slideDown,
    slideUp,
    activeAnimations
  };

export const Motion = {
  reduced,
  animate,
  finish,
  popoverIn,
  dialogIn,
  backdropIn,
  toastIn,
  mountCards,
  swapPages,
  createRipple,
  attachRipple,
  counterReels,
  rollNumber,
  drawLineChart,
  drawAreaChart,
  drawDots,
  drawBars,
  staggerIn,
  slideDown,
  slideUp,
  activeAnimations
};