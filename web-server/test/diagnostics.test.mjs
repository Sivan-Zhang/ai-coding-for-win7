import {test} from 'node:test';
import assert from 'node:assert/strict';
import {explainFailure} from '../src/diagnostics.mjs';
test('响应流中断、超时、上下文超限分别提示，不误报为同一种原因',()=>{
 assert.match(explainFailure('terminated'),/响应流中断/);assert.doesNotMatch(explainFailure('terminated'),/容量超限/);
 assert.match(explainFailure('request timed out'),/等待超时/);assert.match(explainFailure('maximum context length exceeded'),/容量超限/);
 assert.equal(explainFailure('invalid tool arguments'),'invalid tool arguments');
});
