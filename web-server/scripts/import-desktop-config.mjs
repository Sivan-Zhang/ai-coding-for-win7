import fs from 'node:fs/promises';
import path from 'node:path';
import os from 'node:os';
import { fileURLToPath } from 'node:url';
import { atomicJson, readJson } from '../src/storage.mjs';

// Java Properties escapes, continuations and ISO-8859-1 input. Never print values.
export function parseProperties(source) {
  const result = {};
  const logical = source.replace(/\\\r?\n[ \t\f]*/g, '');
  const decode = value => value.replace(/\\u([a-fA-F0-9]{4})|\\(.)/g, (_m, hex, c) => hex ? String.fromCharCode(parseInt(hex,16)) : ({t:'\t',n:'\n',r:'\r',f:'\f'}[c] ?? c));
  for (const line of logical.split(/\r?\n/)) {
    if (/^\s*[#!]/.test(line) || !line.trim()) continue;
    const match = /^\s*((?:\\.|[^=:\s])+)(?:\s*[=:]\s*|\s+)?(.*)$/.exec(line);
    if (match) result[decode(match[1])] = decode(match[2]);
  }
  return result;
}
export async function importDesktopConfig(source, destination) {
  const props = parseProperties(await fs.readFile(source,'latin1'));
  if (!props['api.baseUrl'] || !props['api.model']) throw new Error('旧配置缺少接口地址或模型名称');
  const url = new URL(props['api.baseUrl']);
  if (!['http:','https:'].includes(url.protocol) || url.username || url.password) throw new Error('旧配置接口地址无效');
  const current = await readJson(destination,{});
  const model = {...current.model,baseUrl:props['api.baseUrl'].replace(/\/$/,''),name:props['api.model'],apiKey:props['api.key']||'',maxTokens:Math.min(32768,Math.max(256,Number(props['api.maxTokens'])||8192)),contextWindow:current.model?.contextWindow||32768};
  model.contextWindow=Math.max(model.contextWindow,model.maxTokens+8192);
  await atomicJson(destination,{...current,model});
  return { imported:true, hasApiKey:!!model.apiKey };
}
if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const root = fileURLToPath(new URL('../',import.meta.url));
  const source = process.argv[2] || path.join(os.homedir(),'.ai-coding-client','config.properties');
  await importDesktopConfig(source,path.join(root,'config.local.json'));
  console.log('已将旧版模型连接配置保存至本机 config.local.json；未输出密钥，发布包不会包含此文件。');
}
