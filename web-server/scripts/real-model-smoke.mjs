import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {loadConfig} from '../src/server.mjs';
import {Tasks} from '../src/tasks.mjs';
import {importSkill,selectSkills} from '../src/skills.mjs';
const config=await loadConfig();
if(!config.model.baseUrl||!config.model.name)throw new Error('模型尚未配置');
const directory=await fs.mkdtemp(path.join(os.tmpdir(),'codewise-real-smoke-'));
const project=path.join(directory,'files'),metadata=path.join(directory,'metadata');
await fs.mkdir(project);await fs.mkdir(metadata);
await fs.writeFile(path.join(project,'calculation.js'),'export function add(a,b) { return a-b; }\n');
config.taskTimeoutSeconds=180;
const tasks=new Tasks(config);
async function turn(text,skills=[],authorized=false){
  await tasks.start('smoke',project,metadata,text,[],skills,authorized);
  const deadline=Date.now()+190000;
  while(Date.now()<deadline){
    const state=await tasks.state(metadata);
    if(state.status!=='running'&&!tasks.running('smoke'))return state.messages.at(-1);
    await new Promise(r=>setTimeout(r,500));
  }
  throw new Error('真实模型验证超时');
}
try {
  const result=await turn('这是人工测试项目，不包含真实业务信息。请读取 calculation.js，修复 add 加法函数，使用 propose_file 提出修改，不要声称已应用。最后记住验收标记 BLUE-42。');
  const proposals=JSON.parse(await fs.readFile(path.join(metadata,'proposals.json'),'utf8').catch(()=>'{}'));
  console.log(JSON.stringify({scenario:'真实模型读文件并提出修改',status:result.status,hasAnswer:!!result.assistant,tools:result.trace.filter(t=>t.status==='called').map(t=>t.name),proposalCreated:!!proposals['calculation.js'],error:result.error?.replaceAll(config.model.apiKey||'\u0000','[隐藏]')},null,2));
  if(result.status==='completed'){
    const next=await turn('刚才让你记住的验收标记是什么？只回复标记。');
    console.log(JSON.stringify({scenario:'真实模型重启后多轮记忆',status:next.status,remembered:next.assistant.includes('BLUE-42')},null,2));
  }
  await fs.writeFile(path.join(project,'calculation.py'),'def add(a,b): return a-b\n');
  await fs.writeFile(path.join(project,'test_calculation.py'),'from calculation import add\nassert add(2,3)==5\nprint("TEST_PASS")\n');
  const skillsRoot=path.join(directory,'skills');
  const skill=await importSkill(skillsRoot,{format:'markdown',content:'---\nname: verify-fix\ndescription: Fix code using real tests, then report evidence.\n---\nRun test_calculation.py before changing calculation.py. Read both files, fix through edit_file or propose_file, run the test again. Final report must include SKILL_CHECKED and the real test outcome. Never claim applied.\n'});
  const selected=await selectSkills(skillsRoot,[skill.id]);
  const verified=await turn('请使用本次选中的 verify-fix Skill，解决 calculation.py 的加法错误。你已获得隔离运行测试的授权。请先运行 python3 test_calculation.py 看失败，再修复，再运行同样命令验证。最后报告真实测试结果，提醒尚未应用。',selected,true);
  const runRoot=path.join(metadata,'runs'),runs=[];
  for(const entry of await fs.readdir(runRoot).catch(()=>[]))runs.push(JSON.parse(await fs.readFile(path.join(runRoot,entry,'result.json'),'utf8')));
  runs.sort((a,b)=>a.createdAt.localeCompare(b.createdAt));
  console.log(JSON.stringify({scenario:'真实模型 Skills 与失败→修复→测试闭环',status:verified.status,tools:verified.trace.filter(t=>t.status==='called').map(t=>t.name),exitCodes:runs.map(r=>r.exitCode),readSkill:verified.trace.some(t=>t.name==='read_skill'),skillApplied:verified.assistant.includes('SKILL_CHECKED'),passed:runs.some(r=>r.exitCode===0&&r.stdout.includes('TEST_PASS')),failedBeforeFix:runs.some(r=>r.exitCode!==0)},null,2));
} catch(error) {
  console.log(JSON.stringify({scenario:'真实模型验证',status:'failed',error:String(error.message).replaceAll(config.model.apiKey||'\u0000','[隐藏]')},null,2));
  process.exitCode=1;
} finally {
  await tasks.close();
  await new Promise(r=>setTimeout(r,1000));
  await fs.rm(directory,{recursive:true,force:true});
}
