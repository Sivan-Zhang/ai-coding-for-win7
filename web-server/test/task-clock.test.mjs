import {test} from 'node:test';
import assert from 'node:assert/strict';
import {Tasks} from '../src/tasks.mjs';

test('等待时长使用服务端单调时钟，不依赖浏览器或历史墙上时间',async()=>{
  const tasks=new Tasks({}),meta='clock-fixture';
  const job={metadataRoot:meta,state:{status:'running',messages:[{createdAt:'1970-01-01T00:00:00Z'}]},waitStarted:performance.now()};
  tasks.active.set('fixture',job);
  const first=await tasks.state(meta);
  assert.ok(first.waitMs>=0&&first.waitMs<1000);
  job.waitStarted=performance.now()-45000;
  assert.ok((await tasks.state(meta)).waitMs>=45000);
  job.waitStarted=performance.now();
  assert.ok((await tasks.state(meta)).waitMs<1000);
  assert.equal(job.state.waitMs,undefined);
});
