/* Offline Markdown subset. Untrusted content never enters innerHTML; raw HTML stays text. */
window.CodeWiseMarkdown=function(parent,text,copyText){
  var make=function(tag,value){var n=document.createElement(tag);if(value!==undefined)n.textContent=value;return n;};
  function inline(node,value,depth){
    if(depth>8){node.appendChild(document.createTextNode(value));return;}
    var pattern=/(`[^`\n]+`|\*\*[^*\n]+\*\*|__[^_\n]+__|\*[^*\n]+\*|\[[^\]\n]+\]\([^\s)]+\))/g,last=0,m;
    while((m=pattern.exec(value))){node.appendChild(document.createTextNode(value.slice(last,m.index)));var v=m[0],n;
      if(v[0]==='`')n=make('code',v.slice(1,-1));
      else if(v[0]==='['){var split=v.indexOf(']('),href=v.slice(split+2,-1);n=make('a',v.slice(1,split));if(/^https?:\/\//i.test(href)){n.href=href;n.target='_blank';n.rel='noopener noreferrer';}else n=make('span',v);}
      else{var strong=v.slice(0,2)==='**'||v.slice(0,2)==='__';n=make(strong?'strong':'em');inline(n,v.slice(strong?2:1,strong?-2:-1),depth+1);}
      node.appendChild(n);last=pattern.lastIndex;
    }node.appendChild(document.createTextNode(value.slice(last)));
  }
  var root=make('div');root.className='markdown-body';parent.appendChild(root);
  var lines=String(text).replace(/\r\n?/g,'\n').split('\n'),i=0;
  function cells(line){return line.trim().replace(/^\||\|$/g,'').split('|').map(function(x){return x.trim();});}
  while(i<lines.length){var line=lines[i];if(!line.trim()){i++;continue;}
    var fence=/^\s*(`{3,}|~{3,})([^\s]*)\s*$/.exec(line);
    if(fence){var code=[],close=new RegExp('^\\s*'+fence[1][0]+'{'+fence[1].length+',}\\s*$');i++;while(i<lines.length&&!close.test(lines[i]))code.push(lines[i++]);if(i<lines.length)i++;
      var block=make('div'),head=make('div'),button=make('button','复制');block.className='code-block';head.className='code-header';button.className='copy-button';head.appendChild(make('span',fence[2]||'代码'));head.appendChild(button);block.appendChild(head);block.appendChild(make('pre',code.join('\n')));root.appendChild(block);
      (function(value,b){b.onclick=function(){copyText(value).then(function(){b.textContent='已复制';setTimeout(function(){b.textContent='复制';},1500);});};})(code.join('\n'),button);continue;
    }
    if(i+1<lines.length&&line.includes('|')&&/^\s*\|?\s*:?-{3,}:?\s*(\|\s*:?-{3,}:?\s*)+\|?\s*$/.test(lines[i+1])){
      var wrap=make('div'),table=make('table'),thead=make('thead'),tr=make('tr');wrap.className='markdown-table';cells(line).forEach(function(v){var th=make('th');inline(th,v,0);tr.appendChild(th);});thead.appendChild(tr);table.appendChild(thead);i+=2;var tbody=make('tbody');
      while(i<lines.length&&lines[i].includes('|')&&lines[i].trim()){var row=make('tr');cells(lines[i++]).forEach(function(v){var td=make('td');inline(td,v,0);row.appendChild(td);});tbody.appendChild(row);}table.appendChild(tbody);wrap.appendChild(table);root.appendChild(wrap);continue;
    }
    var h=/^(#{1,6})\s+(.+)$/.exec(line);if(h){var heading=make('h'+h[1].length);inline(heading,h[2],0);root.appendChild(heading);i++;continue;}
    if(/^\s*(---+|\*\*\*+)\s*$/.test(line)){root.appendChild(make('hr'));i++;continue;}
    if(/^\s*>/.test(line)){var quote=make('blockquote');while(i<lines.length&&/^\s*>/.test(lines[i])){var p=make('p');inline(p,lines[i++].replace(/^\s*>\s?/,''),0);quote.appendChild(p);}root.appendChild(quote);continue;}
    var list=/^\s*(?:([-+*])|(\d+)[.)])\s+(.+)$/.exec(line);if(list){var ordered=!!list[2],ul=make(ordered?'ol':'ul');if(ordered)ul.start=Number(list[2]);while(i<lines.length){var item=/^\s*(?:([-+*])|(\d+)[.)])\s+(.+)$/.exec(lines[i]);if(!item||!!item[2]!==ordered)break;var li=make('li');inline(li,item[3],0);ul.appendChild(li);i++;}root.appendChild(ul);continue;}
    var paragraph=make('p');inline(paragraph,line,0);root.appendChild(paragraph);i++;
  }
};
