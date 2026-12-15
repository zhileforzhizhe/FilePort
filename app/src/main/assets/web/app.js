/* FilePort 网页端逻辑：浏览 / 下载 / 上传 */
"use strict";

(function () {
  var TOKEN = location.pathname.split("/").filter(Boolean)[0] || "";
  var BASE = "/" + TOKEN;

  var state = {
    config: { name: "FilePort", upload: false },
    path: "/",
    loading: false,
  };

  var el = {
    siteName: document.getElementById("siteName"),
    crumbs: document.getElementById("crumbs"),
    listMeta: document.getElementById("listMeta"),
    fileList: document.getElementById("fileList"),
    emptyState: document.getElementById("emptyState"),
    emptyTitle: document.getElementById("emptyTitle"),
    emptySub: document.getElementById("emptySub"),
    loading: document.getElementById("loadingState"),
    fabUpload: document.getElementById("fabUpload"),
    btnUploadTop: document.getElementById("btnUploadTop"),
    sheet: document.getElementById("uploadSheet"),
    backdrop: document.getElementById("sheetBackdrop"),
    dropzone: document.getElementById("dropzone"),
    uploadList: document.getElementById("uploadList"),
    uploadTarget: document.getElementById("uploadTarget"),
    fileInput: document.getElementById("fileInput"),
    toast: document.getElementById("toast"),
  };

  // ---------- 工具 ----------

  function api(name, query) {
    var url = BASE + "/api/" + name;
    if (query) url += "?path=" + encodeURIComponent(query);
    return url;
  }

  function fmtSize(n) {
    if (n == null) return "";
    if (n < 1024) return n + " B";
    var units = ["KB", "MB", "GB", "TB"];
    var v = n, i = -1;
    while (v >= 1024 && i < units.length - 1) { v /= 1024; i++; }
    return (v >= 100 ? Math.round(v) : v.toFixed(1)) + " " + units[i];
  }

  function fmtDate(ms) {
    if (!ms) return "";
    var d = new Date(ms);
    var p = function (x) { return (x < 10 ? "0" : "") + x; };
    return d.getFullYear() + "-" + p(d.getMonth() + 1) + "-" + p(d.getDate()) + " " + p(d.getHours()) + ":" + p(d.getMinutes());
  }

  var toastTimer = null;
  function toast(msg) {
    el.toast.textContent = msg;
    el.toast.classList.add("show");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(function () { el.toast.classList.remove("show"); }, 2600);
  }

  function joinPath(dir, name) {
    return (dir === "/" ? "" : dir) + "/" + name;
  }

  // ---------- 图标 ----------

  var EXT_TYPES = {
    image: ["jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "svg", "ico"],
    video: ["mp4", "mkv", "avi", "mov", "webm", "3gp", "flv", "ts"],
    audio: ["mp3", "flac", "wav", "aac", "ogg", "m4a", "opus", "wma"],
    archive: ["zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso"],
    doc: ["txt", "md", "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "epub"],
    apk: ["apk", "apks", "xapk"],
  };

  function typeOf(name, isDir) {
    if (isDir) return "folder";
    var ext = name.split(".").pop().toLowerCase();
    for (var t in EXT_TYPES) {
      if (EXT_TYPES[t].indexOf(ext) >= 0) return t;
    }
    return "file";
  }

  var ICONS = {
    folder: '<path d="M3 6.5A2.5 2.5 0 0 1 5.5 4h3.1c.7 0 1.4.3 1.9.8l1.2 1.2h6.8A2.5 2.5 0 0 1 21 8.5v9a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 17.5v-11Z" fill="currentColor" opacity=".22"/><path d="M3 8.5A2.5 2.5 0 0 1 5.5 6h3.1c.7 0 1.4.3 1.9.8l1.2 1.2h6.8A2.5 2.5 0 0 1 21 10.5v7A2.5 2.5 0 0 1 18.5 20h-13A2.5 2.5 0 0 1 3 17.5v-9Z" fill="currentColor"/>',
    image: '<rect x="3.5" y="5" width="17" height="14" rx="2.5" fill="currentColor" opacity=".22"/><path d="M3.5 15.5 8 11l4.5 4.5M13 14l2.5-2.5 5 5" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"/><circle cx="15.8" cy="9" r="1.4" fill="currentColor"/>',
    video: '<rect x="3" y="5.5" width="13.5" height="13" rx="2.5" fill="currentColor" opacity=".22"/><path d="M16.5 10.5 21 8v8l-4.5-2.5v-3Z" fill="currentColor"/><path d="M10 9.8v4.4L13.6 12 10 9.8Z" fill="currentColor"/>',
    audio: '<path d="M9 17.5V7.2l9-1.7v9.8" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/><circle cx="6.8" cy="17.6" r="2.4" fill="currentColor"/><circle cx="15.8" cy="15.6" r="2.4" fill="currentColor"/>',
    archive: '<rect x="4" y="3.5" width="16" height="17" rx="2.5" fill="currentColor" opacity=".22"/><path d="M12 3.5v4m0 2v2m0 2v2" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/><path d="M10.4 7.4h3.2" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/><rect x="4" y="3.5" width="16" height="17" rx="2.5" fill="none" stroke="currentColor" stroke-width="1.6"/>',
    doc: '<path d="M6 3.5h8L19 8.5v12a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1v-16a1 1 0 0 1 1-1Z" fill="currentColor" opacity=".22"/><path d="M14 3.5V9h5" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round"/><path d="M8.5 13h7M8.5 16.5h7" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"/>',
    apk: '<path d="M6 3.5h12a1.5 1.5 0 0 1 1.5 1.5v13.5a1.5 1.5 0 0 1-1.5 1.5H6a1.5 1.5 0 0 1-1.5-1.5V5A1.5 1.5 0 0 1 6 3.5Z" fill="currentColor" opacity=".22"/><path d="M8.2 7h1.6v1.6H8.2V7Zm6 0h1.6v1.6h-1.6V7Z" fill="currentColor"/><path d="M8.8 10.5c-2 1.3-2.9 3.3-2.6 5.6.3 1.6 1.6 2.3 3.5 2.3h4.6c1.9 0 3.2-.7 3.5-2.3.3-2.3-.6-4.3-2.6-5.6" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"/>',
    file: '<path d="M6 3.5h8L19 8.5v12a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1v-16a1 1 0 0 1 1-1Z" fill="currentColor" opacity=".22"/><path d="M14 3.5V9h5M6 3.5h8L19 8.5v12a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1v-16a1 1 0 0 1 1-1Z" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/>',
  };

  function tileIcon(type) {
    var svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
    svg.setAttribute("viewBox", "0 0 24 24");
    svg.setAttribute("aria-hidden", "true");
    svg.innerHTML = ICONS[type] || ICONS.file;
    return svg;
  }

  // ---------- 渲染 ----------

  function renderCrumbs(path) {
    el.crumbs.textContent = "";
    var btnHome = crumbButton("根目录", "/");
    el.crumbs.appendChild(btnHome);
    var parts = path.split("/").filter(Boolean);
    var acc = "";
    for (var i = 0; i < parts.length; i++) {
      acc += "/" + parts[i];
      (function (target, name, isLast) {
        var sep = document.createElement("span");
        sep.className = "crumb-sep";
        sep.textContent = "/";
        el.crumbs.appendChild(sep);
        var b = crumbButton(name, target);
        if (isLast) {
          b.classList.add("current");
          b.disabled = true;
        }
        el.crumbs.appendChild(b);
      })(acc, parts[i], i === parts.length - 1);
    }
  }

  function crumbButton(name, target) {
    var b = document.createElement("button");
    b.className = "crumb";
    b.textContent = name;
    b.addEventListener("click", function () { navigate(target); });
    return b;
  }

  function renderList(dto) {
    el.fileList.textContent = "";
    var entries = dto.entries || [];
    if (entries.length === 0) {
      el.fileList.hidden = true;
      el.emptyState.hidden = false;
      el.emptyTitle.textContent = state.path === "/" ? "还没有共享目录" : "空文件夹";
      el.emptySub.textContent = state.path === "/" ? "在手机端「共享」页面添加要共享的目录" : "";
      return;
    }
    el.emptyState.hidden = true;
    el.fileList.hidden = false;

    var files = entries.filter(function (e) { return e.t === 1; });
    var totalSize = files.reduce(function (s, e) { return s + (e.s || 0); }, 0);
    el.listMeta.textContent =
      entries.length + " 项" + (files.length ? " · 文件共 " + fmtSize(totalSize) : "");

    entries.forEach(function (entry) {
      el.fileList.appendChild(rowOf(entry));
    });
  }

  function rowOf(entry) {
    var isDir = entry.t === 0;
    var type = isDir ? "folder" : typeOf(entry.n, false);
    var row = document.createElement(isDir ? "button" : "div");
    row.className = "row";
    row.setAttribute("role", "listitem");

    var tile = document.createElement("div");
    tile.className = "tile t-" + type;
    tile.appendChild(tileIcon(type));
    row.appendChild(tile);

    var info = document.createElement("div");
    info.className = "row-info";
    var name = document.createElement("div");
    name.className = "row-name";
    name.textContent = entry.n;
    var sub = document.createElement("div");
    sub.className = "row-sub";
    sub.textContent = isDir ? "" : [fmtSize(entry.s), fmtDate(entry.m)].filter(Boolean).join(" · ");
    info.appendChild(name);
    info.appendChild(sub);
    row.appendChild(info);

    var action = document.createElement("div");
    action.className = "row-action";
    var arrow = document.createElementNS("http://www.w3.org/2000/svg", "svg");
    arrow.setAttribute("viewBox", "0 0 24 24");
    arrow.setAttribute("aria-hidden", "true");
    arrow.innerHTML = isDir
      ? '<path d="M9 6l6 6-6 6" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'
      : '<path d="M12 4v11m0 0 4-4m-4 4-4-4M5 19h14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>';
    action.appendChild(arrow);
    row.appendChild(action);

    if (isDir) {
      row.addEventListener("click", function () {
        navigate(joinPath(state.path, entry.n));
      });
    } else {
      row.style.cursor = "pointer";
      row.addEventListener("click", function () {
        location.href = api("download", joinPath(state.path, entry.n));
      });
    }
    return row;
  }

  // ---------- 导航 ----------

  function navigate(path, replace) {
    state.path = path;
    if (replace) {
      history.replaceState({ path: path }, "", location.pathname);
    } else {
      history.pushState({ path: path }, "", location.pathname);
    }
    load();
  }

  function load() {
    state.loading = true;
    el.loading.hidden = false;
    el.emptyState.hidden = true;
    el.fileList.hidden = true;
    el.listMeta.textContent = "";
    renderCrumbs(state.path);

    fetch(api("list", state.path === "/" ? "" : state.path))
      .then(function (r) {
        if (!r.ok) throw new Error(r.status);
        return r.json();
      })
      .then(function (dto) {
        state.loading = false;
        el.loading.hidden = true;
        renderList(dto);
      })
      .catch(function () {
        state.loading = false;
        el.loading.hidden = true;
        el.fileList.hidden = true;
        el.emptyState.hidden = false;
        el.emptyTitle.textContent = "加载失败";
        el.emptySub.textContent = "请检查网络后刷新重试";
      });
  }

  window.addEventListener("popstate", function (e) {
    state.path = (e.state && e.state.path) || "/";
    load();
  });

  // ---------- 上传 ----------

  var uploadSeq = 0;

  function openSheet() {
    el.uploadTarget.textContent = state.path === "/" ? "根目录" : state.path.split("/").filter(Boolean).pop();
    el.sheet.hidden = false;
    el.backdrop.hidden = false;
    requestAnimationFrame(function () {
      el.sheet.classList.add("show");
      el.backdrop.classList.add("show");
    });
  }

  function closeSheet() {
    el.sheet.classList.remove("show");
    el.backdrop.classList.remove("show");
    setTimeout(function () {
      el.sheet.hidden = true;
      el.backdrop.hidden = true;
    }, 260);
  }

  function uploadFiles(files) {
    if (!files || files.length === 0) return;
    var remaining = files.length;
    var okCount = 0;
    Array.prototype.forEach.call(files, function (file) {
      var item = document.createElement("div");
      item.className = "upload-item";
      var id = "u" + (++uploadSeq);

      var top = document.createElement("div");
      top.className = "upload-item-top";
      var nm = document.createElement("div");
      nm.className = "upload-item-name";
      nm.textContent = file.name;
      var st = document.createElement("div");
      st.className = "upload-item-status";
      st.textContent = "0%";
      top.appendChild(nm);
      top.appendChild(st);

      var progress = document.createElement("div");
      progress.className = "progress";
      var bar = document.createElement("div");
      bar.className = "progress-bar";
      bar.style.width = "0%";
      progress.appendChild(bar);

      item.appendChild(top);
      item.appendChild(progress);
      el.uploadList.appendChild(item);

      var xhr = new XMLHttpRequest();
      xhr.open("POST", api("upload", state.path === "/" ? "" : state.path));
      xhr.upload.addEventListener("progress", function (e) {
        if (e.lengthComputable) {
          var pct = Math.round((e.loaded / e.total) * 100);
          bar.style.width = pct + "%";
          st.textContent = pct + "%";
        }
      });
      xhr.addEventListener("load", function () {
        remaining--;
        if (xhr.status >= 200 && xhr.status < 300) {
          okCount++;
          bar.style.width = "100%";
          st.textContent = "完成";
          st.classList.add("ok");
        } else {
          st.textContent = "失败";
          st.classList.add("err");
        }
        if (remaining === 0) {
          toast(okCount === files.length ? "已上传 " + okCount + " 个文件" : "已上传 " + okCount + "/" + files.length + " 个文件");
          setTimeout(function () { el.uploadList.textContent = ""; }, 1200);
          load();
        }
      });
      xhr.addEventListener("error", function () {
        remaining--;
        st.textContent = "失败";
        st.classList.add("err");
        if (remaining === 0) load();
      });

      var form = new FormData();
      form.append("files", file, file.name);
      xhr.send(form);
    });
  }

  el.dropzone.addEventListener("click", function () { el.fileInput.click(); });
  el.dropzone.addEventListener("keydown", function (e) {
    if (e.key === "Enter" || e.key === " ") { e.preventDefault(); el.fileInput.click(); }
  });
  el.fileInput.addEventListener("change", function () {
    uploadFiles(el.fileInput.files);
    el.fileInput.value = "";
  });

  ["dragenter", "dragover"].forEach(function (ev) {
    el.dropzone.addEventListener(ev, function (e) {
      e.preventDefault();
      el.dropzone.classList.add("dragover");
    });
  });
  ["dragleave", "drop"].forEach(function (ev) {
    el.dropzone.addEventListener(ev, function (e) {
      e.preventDefault();
      el.dropzone.classList.remove("dragover");
    });
  });
  el.dropzone.addEventListener("drop", function (e) {
    if (e.dataTransfer && e.dataTransfer.files) uploadFiles(e.dataTransfer.files);
  });

  // 整页拖放支持
  document.addEventListener("dragover", function (e) {
    if (state.config.upload) e.preventDefault();
  });
  document.addEventListener("drop", function (e) {
    if (state.config.upload && e.dataTransfer && e.dataTransfer.files.length) {
      e.preventDefault();
      uploadFiles(e.dataTransfer.files);
    }
  });

  el.fabUpload.addEventListener("click", openSheet);
  el.btnUploadTop.addEventListener("click", openSheet);
  el.backdrop.addEventListener("click", closeSheet);

  // ---------- 启动 ----------

  fetch(api("config"))
    .then(function (r) { return r.json(); })
    .then(function (cfg) {
      state.config = cfg;
      if (cfg.name) el.siteName.textContent = cfg.name;
      if (cfg.upload) {
        el.fabUpload.hidden = false;
        el.btnUploadTop.hidden = false;
      }
    })
    .catch(function () { /* 配置失败不阻塞浏览 */ });

  history.replaceState({ path: "/" }, "", location.pathname);
  load();
})();
