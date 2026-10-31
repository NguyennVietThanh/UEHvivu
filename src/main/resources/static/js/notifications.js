'use strict';
window.UIFeedback = (() => {
 const region=document.createElement('section');region.className='toast-region';region.setAttribute('aria-label','Thông báo');document.body.append(region);
 let last='',lastAt=0;
 function show(text,type='info') {
  if(!text)return;
  const signature=type+text;if(signature===last&&Date.now()-lastAt<2000)return;
  last=signature;lastAt=Date.now();
  while(region.children.length>=4)region.firstElementChild.remove();
  const card=document.createElement('div');card.className='ui-toast toast-'+type;
  const content=document.createElement('div');content.setAttribute('role',type==='error'?'alert':'status');
  const title=document.createElement('strong');title.textContent=({success:'Thành công',error:'Chưa thể hoàn tất',warning:'Cần kiểm tra',info:'Thông tin',loading:'Đang xử lý'})[type]||'Thông báo';
  const body=document.createElement('p');body.textContent=text;content.append(title,body);
  const icon=document.createElement('span');icon.className='toast-symbol';icon.setAttribute('aria-hidden','true');icon.textContent=({success:'✓',error:'!',warning:'!',info:'i',loading:'…'})[type]||'i';
  const close=document.createElement('button');close.type='button';close.className='toast-close';close.textContent='×';close.setAttribute('aria-label','Đóng thông báo');close.onclick=()=>card.remove();card.append(icon,content,close);region.append(card);
  setTimeout(()=>card.remove(),3000);
 }
 async function confirmAction(text) {
  const dialog=document.createElement('dialog');dialog.className='ui-confirm';
  const title=document.createElement('h2');title.textContent='Xác nhận thao tác';title.id='confirm-title';dialog.setAttribute('aria-labelledby',title.id);
  const body=document.createElement('p');body.textContent=text;
  const actions=document.createElement('div');actions.className='actions';const cancel=document.createElement('button');cancel.type='button';cancel.className='btn outline';cancel.textContent='Quay lại';const accept=document.createElement('button');accept.type='button';accept.className='btn';accept.textContent='Xác nhận';actions.append(cancel,accept);dialog.append(title,body,actions);document.body.append(dialog);
  const previous=document.activeElement;return new Promise(resolve=>{let done=false;const finish=value=>{if(done)return;done=true;dialog.close();dialog.remove();previous?.focus();resolve(value);};cancel.onclick=()=>finish(false);accept.onclick=()=>finish(true);dialog.addEventListener('cancel',e=>{e.preventDefault();finish(false);});dialog.showModal();cancel.focus();});
 }
 try{const flash=JSON.parse(sessionStorage.getItem('uehvivu-feedback')||'null');sessionStorage.removeItem('uehvivu-feedback');if(flash&&Date.now()-flash.at<15000)show(flash.text,'success');}catch{}
 document.querySelectorAll('.notice.success,.notice.error').forEach(el=>{if(el.textContent.trim())show(el.textContent.trim(),el.classList.contains('error')?'error':'success');});
 document.addEventListener('invalid',()=>show('Vui lòng kiểm tra các trường được đánh dấu trước khi tiếp tục.','warning'),true);
 window.addEventListener('offline',()=>show('Đã mất kết nối mạng. Kiểm tra kết nối trước khi gửi lại thao tác.','warning'));
 window.addEventListener('online',()=>show('Kết nối mạng đã được khôi phục.','info'));
 return {show,confirm:confirmAction};
})();
