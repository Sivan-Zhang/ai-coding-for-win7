import fs from 'node:fs/promises';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
const root=fileURLToPath(new URL('../',import.meta.url)),source=path.join(root,'node_modules','codemirror'),destination=path.join(root,'public','vendor','codemirror');
const files=['lib/codemirror.js','lib/codemirror.css','LICENSE','addon/fold/foldcode.js','addon/fold/foldgutter.js','addon/fold/foldgutter.css','addon/fold/brace-fold.js','addon/fold/xml-fold.js','addon/fold/indent-fold.js','addon/edit/matchbrackets.js','addon/search/searchcursor.js','addon/search/search.js','addon/dialog/dialog.js','addon/dialog/dialog.css'];
files.push('addon/runmode/runmode.js');
for(const mode of ['clike','xml','javascript','css','htmlmixed','python','sql','markdown','yaml','shell','properties'])files.push('mode/'+mode+'/'+mode+'.js');
for(const relative of files){await fs.mkdir(path.dirname(path.join(destination,relative)),{recursive:true});await fs.copyFile(path.join(source,relative),path.join(destination,relative));}
console.log('离线编辑器资源已复制，共 '+files.length+' 个文件；包含 MIT 许可证。');
