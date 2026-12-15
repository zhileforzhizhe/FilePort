(function () {
  'use strict';

  var BASE = location.pathname.replace(/\/[^\/]*$/, '');
  var state = { path: [], upload: false };

  var elList = document.getElementById('list');
  var elCrumbs = document.getElementById('crumbs');
  var elEmpty = document.getElementById('empty');
  var elFab = document.getElementById('fab');
  var elFileInput = document.getElementById('file-input');
  var elUploads = document.getElementById('uploads');
  var elToast = document.getElementById('toast');

  var ICONS = {
    folder: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M4 20q-.825 0-1.412-.587Q2 18.825 2 18V6q0-.825.588-1.412Q3.175 4 4 4h6l2 2h8q.825 0 1.413.588Q22 7.175 22 8v10q0 .825-.587 1.413Q20.825 20 20 20H4z"/></svg>',
    file: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M6 2q-.825 0-1.412.587Q4 3.175 4 4v16q0 .825.588 1.413Q5.175 22 6 22h12q.825 0 1.413-.587Q20 20.825 20 20V8l-6-6H6zm7 7V3.5L18.5 9H13z"/></svg>'
  };

  function toast(msg) {
    elToast.textContent = msg;
    elToast.classList.remove('hidden');
    clearTimeout(toast._t);
    toast._t = setTimeout(function () { elToast.classList.add('hidden'); }, 2000);
  }

  function api() { return BASE + '/api/'; }
  function encPath() { return state.path.map(encodeURIComponent).join('/'); }

  function fmtSize(b) {
    if (b < 1024) return b + ' B';
    var u = ['KB', 'MB', 'GB', 'TB'];
    var i = -1;
    do { b /= 1024; i++; } while (b >= 1024 && i < u.length - 1);
    return b.toFixed(1) + ' ' + u[i];
  }

  function fmtDate(ms) {
    function p(n) { return (n < 10 ? '0' : '') + n; }
    var d = new Date(ms);
    return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate()) +
      ' ' + p(d.getHours()) + ':' + p(d.getMinutes());
  }

  function renderCrumbs() {
    elCrumbs.innerHTML = '';
    var root = document.createElement('span');
    root.className = 'crumb' + (state.path.length === 0 ? ' current' : '');
    root.textContent = '根目录';
    root.onclick = function () { state.path = []; load(); };
    elCrumbs.appendChild(root);
    state.path.forEach(function (seg, i) {
      var sep = document.createElement('span');
      sep.className = 'crumb-sep';
      sep.textContent = '/';
      elCrumbs.appendChild(sep);
      var c = document.createElement('span');
      c.className = 'crumb' + (i === state.path.length - 1 ? ' current' : '');
      c.textContent = seg;
      (function (idx) {
        c.onclick = function () { state.path = state.path.slice(0, idx + 1); load(); };
      })(i);
      elCrumbs.appendChild(c);
    });
  }

  function load() {
    fetch(api() + 'list?path=' + encPath())
      .then(function (r) {
        if (r.status === 403) throw new Error('denied');
        if (!r.ok) throw new Error('http ' + r.status);
        return r.json();
      })
      .then(render)
      .catch(function (e) {
        if (e.message === 'denied') toast('无权访问或链接已失效');
        else toast('加载失败');
      });
  }

  function render(d) {
    renderCrumbs();
    elList.innerHTML = '';
    elEmpty.classList.toggle('hidden', d.entries.length > 0);
    d.entries.forEach(function (e) {
      var row = document.createElement('div');
      row.className = 'row';

      var icon = document.createElement('div');
      icon.className = 'icon';
      icon.innerHTML = e.t === 0 ? ICONS.folder : ICONS.file;

      var meta = document.createElement('div');
      meta.className = 'meta';
      var name = document.createElement('div');
      name.className = 'name';
      name.textContent = e.n;
      var sub = document.createElement('div');
      sub.className = 'sub';
      sub.textContent = e.t === 0 ? '目录' : fmtSize(e.s) + ' · ' + fmtDate(e.m);
      meta.appendChild(name);
      meta.appendChild(sub);

      row.appendChild(icon);
      row.appendChild(meta);
      elList.appendChild(row);

      if (e.t === 0) {
        row.onclick = function () { state.path.push(e.n); load(); };
      } else {
        row.onclick = function () {
          location.href = api() + 'download?path=' +
            encodeURIComponent(state.path.concat([e.n]).join('/'));
        };
      }
    });
  }

  function initUpload() {
    fetch(api() + 'config')
      .then(function (r) { return r.json(); })
      .then(function (c) {
        state.upload = !!c.upload;
        elFab.classList.toggle('hidden', !state.upload);
      })
      .catch(function () { });
  }

  function uploadFiles(files) {
    elUploads.classList.remove('hidden');
    var title = document.createElement('div');
    title.className = 'u-title';
    title.textContent = '正在上传 ' + files.length + ' 个文件';
    elUploads.appendChild(title);
    var bars = [];
    Array.prototype.forEach.call(files, function (f) {
      var item = document.createElement('div');
      item.className = 'u-item';
      var nm = document.createElement('div');
      nm.className = 'u-name';
      nm.textContent = f.name;
      var bar = document.createElement('div');
      bar.className = 'u-bar';
      var fill = document.createElement('div');
      fill.className = 'u-fill';
      bar.appendChild(fill);
      item.appendChild(nm);
      item.appendChild(bar);
      elUploads.appendChild(item);
      bars.push({ fill: fill, file: f });
    });

    var done = 0;
    bars.forEach(function (b) {
      var xhr = new XMLHttpRequest();
      var fd = new FormData();
      fd.append('file', b.file, b.file.name);
      xhr.open('POST', api() + 'upload?path=' + encPath());
      xhr.upload.onprogress = function (ev) {
        if (ev.lengthComputable) {
          b.fill.style.width = Math.round(ev.loaded / ev.total * 100) + '%';
        }
      };
      xhr.onload = function () {
        b.fill.style.width = '100%';
        done++;
        if (done === bars.length) {
          setTimeout(function () {
            elUploads.classList.add('hidden');
            elUploads.innerHTML = '';
            load();
          }, 600);
        }
      };
      xhr.onerror = function () {
        done++;
        toast('上传失败：' + b.file.name);
        if (done === bars.length) {
          elUploads.classList.add('hidden');
          elUploads.innerHTML = '';
        }
      };
      xhr.send(fd);
    });
  }

  elFab.addEventListener('click', function () { elFileInput.click(); });
  elFileInput.addEventListener('change', function () {
    if (elFileInput.files.length > 0) uploadFiles(elFileInput.files);
    elFileInput.value = '';
  });

  initUpload();
  load();
})();
