(function () {
    "use strict";
    if (!/^https?:$/.test(location.protocol) || !document.body) return;
    var panelId = "codewise-page-capture";
    var previous = document.getElementById(panelId);
    if (previous) previous.parentNode.removeChild(previous);

    var limit = 52000, chunks = [], length = 0, clipped = false;
    var links = [], seen = Object.create(null), scanned = [];
    var blockedFrames = 0;
    var skip = /^(SCRIPT|STYLE|NOSCRIPT|TEMPLATE|INPUT|TEXTAREA|SELECT|BUTTON|OBJECT|EMBED|CANVAS|SVG)$/;
    var block = /^(H[1-6]|P|DIV|ARTICLE|SECTION|MAIN|HEADER|FOOTER|ASIDE|UL|OL|LI|DL|DT|DD|PRE|BLOCKQUOTE|TR)$/;

    function add(text) {
        if (length + text.length > limit) clipped = true;
        var allowed = Math.max(0, limit - length);
        text = text.slice(0, allowed);
        if (/[\uD800-\uDBFF]$/.test(text)) text = text.slice(0, -1);
        chunks.push(text);
        length += text.length;
    }

    function visible(node) {
        var style = node.ownerDocument.defaultView.getComputedStyle(node);
        return !node.hidden && style.display !== "none" && style.opacity !== "0" && style.visibility === "visible";
    }

    function readFrame(frame, depth) {
        if (scanned.indexOf(frame) >= 0 || !frame.getClientRects().length) return;
        if (depth >= 5 || scanned.length >= 32) { clipped = true; return; }
        for (var ancestor = frame; ancestor; ancestor = ancestor.parentElement) {
            if (!visible(ancestor)) return;
        }
        scanned.push(frame);
        var child = frame.contentDocument;
        if (!child || !child.body) { blockedFrames++; return; }
        add("\n\n");
        walk(child.body, false, depth + 1);
        add("\n\n");
    }

    function walk(node, preformatted, depth) {
        if (length >= limit) { clipped = true; return; }
        if (node.nodeType === 3) {
            add(preformatted ? node.nodeValue : node.nodeValue.replace(/\s+/g, " "));
            return;
        }
        if (node.nodeType !== 1 || skip.test(node.tagName) || node.isContentEditable || !visible(node)) return;
        var tag = node.tagName;
        if (tag === "IFRAME" || tag === "FRAME") { readFrame(node, depth); return; }
        if (tag === "BR") { add("\n"); return; }
        if (block.test(tag)) add("\n");
        if (tag === "LI") add("• ");
        if (tag === "A" && node.hasAttribute("href") && links.length < 25 && node.getClientRects().length) {
            var address = node.href;
            if (/^https?:\/\//i.test(address) && !/^https?:\/\/[^/]*@/i.test(address)) {
                address = address.split(/[?#]/)[0];
                if (address.length <= 240 && !seen[address]) { seen[address] = true; links.push(address); }
            }
        }
        for (var child = node.firstChild; child; child = child.nextSibling) {
            if (length >= limit) { clipped = true; break; }
            walk(child, preformatted || tag === "PRE", depth);
        }
        if (tag === "TD" || tag === "TH") {
            if (node.nextElementSibling) add("\t");
        } else if (block.test(tag)) add("\n");
    }

    var focusedDocument = document;
    for (var level = 0; level < 5; level++) {
        var active = focusedDocument.activeElement;
        if (!active || !/^(IFRAME|FRAME)$/.test(active.tagName) || !active.contentDocument) break;
        focusedDocument = active.contentDocument;
    }
    var selection = focusedDocument.getSelection();
    var selected = selection && selection.toString().trim();
    if (selected) add(selected);
    else {
        var root = document.querySelector("main, [role=main], article") || document.body;
        if (!visible(root) || !root.getClientRects().length) root = document.body;
        walk(root, false, 0);
        if (root !== document.body) {
            var frames = document.querySelectorAll("iframe, frame");
            for (var index = 0; index < frames.length && length < limit; index++) readFrame(frames[index], 0);
        }
    }
    var text = chunks.join("").replace(/ *\n */g, "\n").replace(/\n{3,}/g, "\n\n").trim();
    if (!text) { alert("没有提取到正文，请选中网页上的文字后重试。"); return; }
    if (links.length) text += "\n\n页面链接\n" + links.join("\n");
    if (clipped) text += "\n\n[内容过长，已截取前部。请分段选中并采集剩余部分。]";
    if (blockedFrames) text += "\n\n[有 " + blockedFrames + " 个内嵌区域受浏览器隔离限制或尚未加载。请直接选中该区域的正文并复制。]";
    var source = location.protocol + "//" + location.host + location.pathname;
    var capture = "CODEWISE_PAGE_V1\n" + document.title.replace(/[\r\n]+/g, " ").slice(0, 160)
        + "\n" + source.slice(0, 500) + "\n" + text;

    var panel = document.createElement("div");
    panel.id = panelId;
    panel.style.cssText = "position:fixed;z-index:2147483647;top:8%;left:50%;transform:translateX(-50%);box-sizing:border-box;width:640px;max-width:92vw;padding:16px;border:1px solid #a5b7cb;border-radius:8px;background:#fff;color:#19314a;box-shadow:0 8px 34px #0005;font:14px sans-serif;";
    var heading = document.createElement("div");
    heading.textContent = "智码网页采集 · 按 Ctrl+C 复制，回智码预览";
    heading.style.cssText = "margin-bottom:10px;font-weight:bold;";
    var preview = document.createElement("textarea");
    preview.value = capture;
    preview.readOnly = true;
    preview.setAttribute("aria-label", "待复制的网页内容");
    preview.style.cssText = "display:block;box-sizing:border-box;width:100%;height:36vh;margin:0 0 10px;padding:8px;background:#f6f8fc;color:#19314a;";
    var close = document.createElement("button");
    close.type = "button";
    close.textContent = "关闭";
    close.addEventListener("click", function () { panel.parentNode.removeChild(panel); });
    panel.appendChild(heading);
    panel.appendChild(preview);
    panel.appendChild(close);
    document.body.appendChild(panel);
    preview.focus();
    preview.select();

    function copied() {
        panel.removeChild(preview);
        heading.textContent = "已采集网页内容，返回智码查看预览";
        setTimeout(function () { if (panel.parentNode) panel.parentNode.removeChild(panel); }, 2800);
    }
    try {
        if (document.execCommand("copy")) { copied(); return; }
    } catch (ignored) {}
    if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(capture).then(copied, function () {});
    }
}());
