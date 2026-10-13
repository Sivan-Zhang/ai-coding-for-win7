import fs from 'node:fs/promises';
import path from 'node:path';
import { randomUUID } from 'node:crypto';
import { createReadStream } from 'node:fs';
import { pipeline } from 'node:stream/promises';
import { Writable } from 'node:stream';
import yauzl from 'yauzl';
import yazl from 'yazl';

export class HttpError extends Error {
  constructor(status, message) { super(message); this.status = status; }
}
export const id = () => randomUUID();
export function safeRelative(value) {
  if (typeof value !== 'string' || !value || value.length > 700 || /[\x00-\x1f<>:"|?*]/.test(value)) throw new HttpError(400, '文件路径无效');
  const normalized = value.replaceAll('\\', '/');
  if (normalized.startsWith('/') || normalized.split('/').some(p => !p || p === '.' || p === '..' || /[. ]$/.test(p) || /^(con|prn|aux|nul|com[1-9]|lpt[1-9])(\.|$)/i.test(p))) throw new HttpError(400, '不允许访问项目以外的路径或保留文件名');
  return normalized;
}
export async function safePath(root, relative, createParent = false) {
  relative = safeRelative(relative);
  const resolvedRoot = path.resolve(root);
  const target = path.resolve(resolvedRoot, relative);
  if (!target.startsWith(resolvedRoot + path.sep)) throw new HttpError(400, '路径超出项目范围');
  let current = resolvedRoot;
  const rootInfo = await fs.lstat(current);
  if (rootInfo.isSymbolicLink()) throw new HttpError(400, '项目目录不能是链接');
  for (const segment of relative.split('/')) {
    current = path.join(current, segment);
    try { if ((await fs.lstat(current)).isSymbolicLink()) throw new HttpError(400, '不允许访问符号链接'); }
    catch (error) { if (error.code !== 'ENOENT') throw error; }
  }
  if (createParent) await fs.mkdir(path.dirname(target), { recursive: true });
  return target;
}
export async function readJson(file, fallback) {
  try { return JSON.parse(await fs.readFile(file, 'utf8')); }
  catch (error) { if (error.code === 'ENOENT') return fallback; throw error; }
}
export async function atomicJson(file, data) {
  await fs.mkdir(path.dirname(file), { recursive: true });
  const temp = file + '.' + id() + '.tmp';
  await fs.writeFile(temp, JSON.stringify(data, null, 2), { mode: 0o600 });
  try {
    for(let attempt=0;;attempt++) {
      try {await fs.rename(temp,file);break;}
      catch(error){if(!['EPERM','EACCES','EBUSY'].includes(error.code)||attempt>=4)throw error;await new Promise(resolve=>setTimeout(resolve,50*2**attempt));}
    }
  } finally {await fs.unlink(temp).catch(error=>{if(error.code!=='ENOENT')throw error;});}
}
export async function listFiles(root, limit = 10000) {
  const result = [];
  async function visit(directory, prefix) {
    for (const item of await fs.readdir(directory, { withFileTypes: true })) {
      if (item.isSymbolicLink()) continue;
      const relative = prefix + item.name;
      if (item.isDirectory()) await visit(path.join(directory, item.name), relative + '/');
      else if (item.isFile()) {
        result.push({ path: relative, size: (await fs.stat(path.join(directory, item.name))).size });
        if (result.length > limit) throw new HttpError(413, '项目文件数量超过限制');
      }
    }
  }
  await visit(root, '');
  return result.sort((a,b) => a.path.localeCompare(b.path));
}
export async function extractZip(archive, destination, { maxFiles, maxExpandedMB }) {
  const zip = await new Promise((resolve, reject) => yauzl.open(archive, { lazyEntries: true, validateEntrySizes: true }, (error, value) => error ? reject(error) : resolve(value)));
  let count = 0, total = 0;
  const seen = new Set();
  await new Promise((resolve, reject) => {
    let stopped = false;
    const fail = error => { if (!stopped) { stopped = true; zip.close(); reject(error); } };
    zip.on('error', fail);
    zip.on('end', resolve);
    zip.on('entry', async entry => {
      try {
        if (++count > maxFiles) throw new HttpError(413, '压缩包文件数量超过限制');
        if ((((entry.externalFileAttributes >>> 16) & 0o170000) === 0o120000) || entry.generalPurposeBitFlag & 1) throw new HttpError(400, '压缩包不能含链接或加密文件');
        const relative = safeRelative(entry.fileName.replace(/\/$/, ''));
        const key = relative.toLowerCase();
        if (seen.has(key)) throw new HttpError(400, '压缩包包含重复路径');
        seen.add(key);
        if (entry.fileName.endsWith('/')) { await fs.mkdir(await safePath(destination, relative), { recursive: true }); zip.readEntry(); return; }
        total += entry.uncompressedSize;
        if (total > maxExpandedMB * 1024 * 1024) throw new HttpError(413, '解压后文件大小超过限制');
        const file = await safePath(destination, relative, true);
        const input = await new Promise((r,j) => zip.openReadStream(entry, (e,s) => e ? j(e) : r(s)));
        const handle = await fs.open(file, 'wx');
        try { await pipeline(input, handle.createWriteStream()); } finally { await handle.close().catch(()=>{}); }
        if (!stopped) zip.readEntry();
      } catch(error) { fail(error); }
    });
    zip.readEntry();
  });
  return { count, total };
}
export async function zipFiles(root, files, response) {
  const archive = new yazl.ZipFile();
  for (const item of files) archive.addFile(await safePath(root, item.path), item.path);
  archive.end();
  await pipeline(archive.outputStream, response);
}
export async function copyStreamLimited(input, destination, limit) {
  let bytes = 0;
  const handle = await fs.open(destination, 'wx');
  try {
    await pipeline(input, new Writable({
      write(chunk, encoding, done) {
        bytes += chunk.length;
        if (bytes > limit) return done(new HttpError(413, '上传大小超过限制'));
        handle.write(chunk).then(()=>done(), done);
      }
    }));
  } finally { await handle.close(); }
  return bytes;
}
