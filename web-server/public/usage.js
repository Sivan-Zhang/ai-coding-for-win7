(function(){'use strict';var csrf='',lastActivity=Date.now(),sending=false;
 ['pointerdown','pointermove','keydown','scroll'].forEach(function(name){window.addEventListener(name,function(){lastActivity=Date.now();},{passive:true});});
 async function pulse(){if(sending)return;sending=true;try{if(!csrf){var me=await fetch('/api/me');if(!me.ok)return;csrf=(await me.json()).csrf;}var active=document.visibilityState==='visible'&&document.hasFocus()&&Date.now()-lastActivity<120000;var r=await fetch('/api/usage/heartbeat',{method:'POST',credentials:'same-origin',headers:{'Content-Type':'application/json','X-CSRF-Token':csrf},body:JSON.stringify({active:active})});if(r.status===401||r.status===403)csrf='';}catch(ignore){}finally{sending=false;}}
 setInterval(pulse,30000);setTimeout(pulse,2000);
})();
