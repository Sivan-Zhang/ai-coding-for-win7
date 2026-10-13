(function(root){
  'use strict';
  function diff(before,after){
    var a=before===''?[]:before.split('\n'),b=after===''?[]:after.split('\n'),start=0,end=0,rows=[];
    while(start<a.length&&start<b.length&&a[start]===b[start])start++;
    while(end<a.length-start&&end<b.length-start&&a[a.length-1-end]===b[b.length-1-end])end++;
    var x=a.slice(start,a.length-end),y=b.slice(start,b.length-end);
    for(var i=0;i<start;i++)rows.push({kind:'same',text:a[i]});
    if(x.length*y.length<=1000000){
      var dp=Array.from({length:x.length+1},function(){return new Uint32Array(y.length+1);});
      for(i=x.length-1;i>=0;i--)for(var j=y.length-1;j>=0;j--)dp[i][j]=x[i]===y[j]?dp[i+1][j+1]+1:Math.max(dp[i+1][j],dp[i][j+1]);
      i=0;j=0;while(i<x.length||j<y.length){if(i<x.length&&j<y.length&&x[i]===y[j]){rows.push({kind:'same',text:x[i++]});j++;}else if(i<x.length&&(j===y.length||dp[i+1][j]>=dp[i][j+1]))rows.push({kind:'removed',text:x[i++]});else rows.push({kind:'added',text:y[j++]});}
    }else{x.forEach(function(text){rows.push({kind:'removed',text:text});});y.forEach(function(text){rows.push({kind:'added',text:text});});}
    for(i=a.length-end;i<a.length;i++)rows.push({kind:'same',text:a[i]});
    var old=0,next=0;rows.forEach(function(r){r.oldLine=r.kind==='added'?'':++old;r.newLine=r.kind==='removed'?'':++next;});return rows;
  }
  root.CodeWiseDiff=diff;if(typeof module!=='undefined')module.exports=diff;
})(typeof window==='undefined'?globalThis:window);
