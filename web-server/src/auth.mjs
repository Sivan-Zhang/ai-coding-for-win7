import { randomBytes, scrypt as scryptCallback, timingSafeEqual } from 'node:crypto';
import { promisify } from 'node:util';
import { atomicJson, readJson, HttpError, id } from './storage.mjs';
import path from 'node:path';
const scrypt = promisify(scryptCallback);
export class Auth {
  constructor(root, allowRegistration) {
    this.file = path.join(root, 'users.json'); this.allowRegistration = allowRegistration;
    this.sessions = new Map(); this.rate = new Map(); this.queue = Promise.resolve();
  }
  async accounts() { return readJson(this.file, []); }
  public(user) { return { id: user.id, username: user.username, admin: user.admin, disabled:!!user.disabled }; }
  async manage(actor,targetId,body) {
    if(!actor.admin)throw new HttpError(403,'仅管理员可管理用户');
    const run=this.queue.then(async()=>{
      const users=await this.accounts(),target=users.find(u=>u.id===targetId);if(!target)throw new HttpError(404,'用户不存在');
      if(body.admin!==undefined&&typeof body.admin!=='boolean'||body.disabled!==undefined&&typeof body.disabled!=='boolean')throw new HttpError(400,'用户状态格式错误');
      if(targetId===actor.id&&(body.disabled===true||body.admin===false))throw new HttpError(400,'不能停用自己或取消自己的管理权限');
      const next={...target,...(body.admin!==undefined?{admin:body.admin}:{}),...(body.disabled!==undefined?{disabled:body.disabled}:{})};
      if(!users.some(u=>u.id!==targetId&&u.admin&&!u.disabled)&&(!next.admin||next.disabled))throw new HttpError(400,'至少保留一个可用管理员');
      if(body.password!==undefined){if(typeof body.password!=='string'||body.password.length<10||body.password.length>128)throw new HttpError(400,'新密码需为10–128位');next.salt=randomBytes(16).toString('hex');next.hash=(await scrypt(body.password,next.salt,64)).toString('hex');}
      users[users.indexOf(target)]=next;await atomicJson(this.file,users);
      for(const [token,session] of this.sessions)if(session.user.id===targetId)this.sessions.delete(token);
      return this.public(next);
    });this.queue=run.catch(()=>{});return run;
  }
  async register(username, password) {
    const run = this.queue.then(async()=> {
      const users = await this.accounts();
      if (users.length && !this.allowRegistration) throw new HttpError(403, '管理员已关闭自主注册');
      if (!/^[\p{L}\p{N}_-]{2,30}$/u.test(username || '')) throw new HttpError(400, '用户名需为 2–30 位字母、汉字、数字或下划线');
      if (typeof password !== 'string' || password.length < 10 || password.length > 128) throw new HttpError(400, '密码需为 10–128 位');
      if (users.some(u => u.username.toLowerCase() === username.toLowerCase())) throw new HttpError(409, '用户名已存在');
      const salt = randomBytes(16).toString('hex');
      const user = { id: id(), username, admin: users.length === 0, salt, hash: (await scrypt(password, salt, 64)).toString('hex') };
      users.push(user); await atomicJson(this.file, users); return user;
    });
    this.queue = run.catch(()=>{}); return run;
  }
  async login(username, password, address) {
    const now = Date.now();
    const state = this.rate.get(address);
    if (state && now - state.since < 60000 && state.count >= 15) throw new HttpError(429, '尝试次数较多，请稍后再试');
    this.rate.set(address, state && now-state.since < 60000 ? { ...state, count: state.count+1 } : { since: now, count: 1 });
    const user = (await this.accounts()).find(u=>u.username.toLowerCase() === String(username).toLowerCase());
    const calculated = await scrypt(String(password || '').slice(0,128), user?.salt || 'dummy-account', 64);
    if (!user || user.disabled || !timingSafeEqual(calculated, Buffer.from(user.hash,'hex'))) throw new HttpError(401, '用户名或密码错误，或账号已停用');
    this.rate.delete(address); return user;
  }
  issue(user) {
    const token = randomBytes(32).toString('hex'), csrf = randomBytes(24).toString('hex');
    this.sessions.set(token, { user: this.public(user), csrf, expires: Date.now()+12*3600000 });
    for (const [key, value] of this.sessions) if (value.expires < Date.now()) this.sessions.delete(key);
    return { token, csrf, user: this.public(user) };
  }
  session(request, mutation = false) {
    const token = /(?:^|;\s*)codewise=([a-f0-9]{64})(?:;|$)/.exec(request.headers.cookie || '')?.[1];
    const session = this.sessions.get(token);
    if (!session || session.expires < Date.now()) throw new HttpError(401, '请登录后使用');
    if (mutation && request.headers['x-csrf-token'] !== session.csrf) throw new HttpError(403, '会话校验失败，请刷新页面');
    return session;
  }
  logout(request) {
    const token = /codewise=([a-f0-9]{64})/.exec(request.headers.cookie || '')?.[1]; this.sessions.delete(token);
  }
}
