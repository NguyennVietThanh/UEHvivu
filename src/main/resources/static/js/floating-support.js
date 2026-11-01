'use strict';
(() => {
 if(document.querySelector('.floating-support'))return;
 const group=document.createElement('nav');group.className='floating-support';group.setAttribute('aria-label','Hỗ trợ nhanh');
 const decorate=(node,label)=>{node.className='floating-support-control';node.setAttribute('aria-label',label);const tip=document.createElement('span');tip.className='floating-support-label';tip.textContent=label;node.append(tip);};
 const top=document.createElement('button');top.type='button';decorate(top,'Lên đầu trang');
 const updateTopVisibility=()=>{top.hidden=window.scrollY<=1;};
 updateTopVisibility();
 window.addEventListener('scroll',updateTopVisibility,{passive:true});
 window.addEventListener('pageshow',updateTopVisibility);
 top.insertAdjacentHTML('afterbegin','<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 21V3m-7 7 7-7 7 7"/></svg>');
 top.addEventListener('click',()=>window.scrollTo({top:0,behavior:matchMedia('(prefers-reduced-motion: reduce)').matches?'instant':'smooth'}));group.append(top);
 // Staff pages need the chat inbox, not a "chat with support on Zalo" button.
 const url=document.body.classList.contains('admin-shell')?'':document.querySelector('meta[name="zalo-support-url"]')?.content||'';
 if(/^https:\/\/(?:www\.)?zalo\.me\/[A-Za-z0-9_-]+$/.test(url)){
  const link=document.createElement('a');decorate(link,'Chat Zalo với CSKH (mở tab mới)');link.classList.add('floating-support-zalo-link');link.href=url;link.target='_blank';link.rel='noopener noreferrer';
  const mark=document.createElement('span');mark.className='floating-support-zalo';mark.textContent='Zalo';mark.setAttribute('aria-hidden','true');link.prepend(mark);group.append(link);
 }
 document.body.append(group);
})();
