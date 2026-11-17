'use strict';
window.addEventListener('DOMContentLoaded',()=>{
 const host=document.querySelector('.floating-support');if(!host)return;
 const admin=!!document.querySelector('meta[name="chat-admin"]'),canDelete=!!document.querySelector('meta[name="chat-can-delete"]'),authenticated=!!document.querySelector('meta[name="chat-authenticated"]');
 const launcher=document.createElement('button');launcher.type='button';launcher.className='floating-support-control floating-support-chat';launcher.setAttribute('aria-label',admin?'Hộp thư CSKH':'Chat với UEHvivu');launcher.setAttribute('aria-expanded','false');launcher.innerHTML='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M21 11a9 9 0 0 1-9 9H4l-3 2 1-7a9 9 0 1 1 19-4Z"/><path d="M7 10h10M7 14h6"/></svg>';host.append(launcher);
 const panel=document.createElement('section');panel.className='ueh-chat';panel.hidden=true;panel.id='ueh-chat';panel.setAttribute('role','dialog');panel.setAttribute('aria-label','Chat CSKH UEHvivu');launcher.setAttribute('aria-controls',panel.id);
 panel.innerHTML='<header><span class="ueh-chat-avatar" aria-hidden="true">✦</span><div class="ueh-chat-heading"><span class="ueh-chat-eyebrow">ĐỒNG HÀNH CÙNG BẠN</span><strong>UEHvivu Care</strong><small>Để mỗi chuyến đi thêm trọn vẹn</small></div><button type="button" class="ueh-chat-close" aria-label="Đóng chat">×</button></header><div class="ueh-chat-info">Tin nhắn được lưu · CSKH phản hồi khi có thể</div>';
 const close=()=>{panel.hidden=true;launcher.setAttribute('aria-expanded','false');launcher.focus();};panel.querySelector('.ueh-chat-close').onclick=close;panel.addEventListener('keydown',e=>{if(e.key==='Escape')close();});document.body.append(panel);
 let refresh=async()=>{};
 launcher.onclick=()=>{panel.hidden=!panel.hidden;launcher.setAttribute('aria-expanded',String(!panel.hidden));if(!panel.hidden){panel.querySelector('.ueh-chat-close').focus();refresh();}};
 if(!authenticated){const p=document.createElement('p');p.className='ueh-chat-login';p.textContent='Đăng nhập để gửi tin nhắn và xem lại phản hồi riêng của bạn. ';const a=document.createElement('a');a.href='/login?next='+encodeURIComponent(location.pathname+location.search);a.textContent='Đăng nhập';p.append(a);panel.append(p);return;}
 let customer='',version=0,last=0,first=0,busy=false,loaded=false,pendingKey=null,sending=false;
 let select,remove,inbox='';
 if(admin){select=document.createElement('select');select.setAttribute('aria-label','Chọn khách hàng');panel.append(select);select.onchange=()=>{customer=select.value;version++;last=0;first=0;loaded=false;pendingKey=null;input.value='';older.hidden=true;list.replaceChildren();controls();refresh();};}
 const older=document.createElement('button');older.type='button';older.className='ueh-chat-older';older.textContent='Xem tin nhắn cũ hơn';older.hidden=true;panel.append(older);
 const list=document.createElement('div');list.className='ueh-chat-list';list.setAttribute('role','log');list.setAttribute('aria-live','polite');panel.append(list);
 list.dataset.empty=admin?'Chọn khách hàng để bắt đầu hỗ trợ.':'Xin chào! Bạn đang lên kế hoạch cho chuyến đi nào?';
 const form=document.createElement('form');form.innerHTML='<textarea required maxlength="2000" enterkeyhint="send" aria-label="Nội dung tin nhắn (Enter để gửi, Shift+Enter để xuống dòng)" placeholder="Bạn cần UEHvivu hỗ trợ điều gì?"></textarea><button type="submit" aria-label="Gửi tin nhắn" title="Gửi tin nhắn"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true"><path d="m21 3-7 18-4-7-7-4 18-7ZM10 14 21 3"/></svg></button>';panel.append(form);
 const status=document.createElement('p');status.className='ueh-chat-status';status.setAttribute('role','status');panel.append(status);
 const input=form.querySelector('textarea'),send=form.querySelector('button');
 let deleting=false;
 // Admin deletes the whole conversation for both sides; a customer only clears it from their own view (staff keep the history).
 remove=document.createElement('button');remove.type='button';remove.className='ueh-chat-delete';remove.title=admin?'Xóa vĩnh viễn cuộc trò chuyện':'Xóa cuộc trò chuyện';remove.setAttribute('aria-label',remove.title);remove.hidden=true;remove.innerHTML='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 7h16M10 11v6M14 11v6M6 7l1 12a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2l1-12M9 7V4h6v3"/></svg>';panel.querySelector('.ueh-chat-close').before(remove);
 remove.onclick=async()=>{
  if(sending||deleting||!(admin?customer:last))return;
  const target=customer;
  if(!await window.UIFeedback.confirm(admin?'Xóa vĩnh viễn toàn bộ cuộc trò chuyện với '+target+'? Tin nhắn sẽ mất ở cả hai phía và không thể khôi phục.':'Xóa cuộc trò chuyện khỏi khung chat của bạn? CSKH UEHvivu vẫn lưu tin nhắn để tiếp tục hỗ trợ khi bạn cần.'))return;
  if(sending||deleting||customer!==target)return;
  deleting=true;version++;controls();if(select)select.disabled=true;
  try{await api(admin?'/admin/chat/messages?email='+encodeURIComponent(target):'/account/chat','DELETE');last=0;first=0;loaded=false;list.replaceChildren();older.hidden=true;
   if(admin){customer='';pendingKey=null;input.value='';[...select.options].find(o=>o.value===target)?.remove();select.value='';}
   status.textContent='Đã xóa cuộc trò chuyện.';window.UIFeedback.show('Đã xóa cuộc trò chuyện.','success');}
  catch(e){status.textContent=e.message;}
  finally{deleting=false;if(select)select.disabled=false;controls();(admin?select:input).focus();await refresh();}
 };
 const controls=()=>{send.disabled=sending||deleting||(admin&&!customer);remove.hidden=!(admin?customer&&canDelete:last);remove.disabled=sending||deleting;};
 const endpoint=()=>admin?'/admin/chat/messages?email='+encodeURIComponent(customer):'/account/chat';
 const query=(path,name,value)=>path+(path.includes('?')?'&':'?')+name+'='+value;
 function draw(rows,prepend=false){const fragment=document.createDocumentFragment();for(const row of rows){const item=document.createElement('div');item.className='ueh-chat-message'+(row.fromAdmin===admin?' mine':'');item.textContent=row.body;const time=document.createElement('small');time.textContent=(row.fromAdmin?'CSKH':admin?'Khách hàng':'Bạn')+' · '+new Date(row.createdAt).toLocaleString('vi-VN');item.append(time);fragment.append(item);}if(prepend){const height=list.scrollHeight;list.prepend(fragment);list.scrollTop+=list.scrollHeight-height;}else{const near=list.scrollHeight-list.scrollTop-list.clientHeight<80;list.append(fragment);if(near||!loaded)list.scrollTop=list.scrollHeight;}if(rows.length){first=first?Math.min(first,rows[0].id):rows[0].id;last=Math.max(last,rows[rows.length-1].id);}}
 refresh=async()=>{if(busy||deleting||panel.hidden||document.hidden)return;busy=true;const token=version;try{
  // Rebuild the options only when the inbox changed, so a dropdown the admin has open is not reset every poll.
  if(admin){const threads=await api('/admin/chat');if(token!==version)return;const signature=JSON.stringify(threads);if(signature!==inbox){inbox=signature;select.replaceChildren();const blank=document.createElement('option');blank.value='';blank.textContent=threads.length?'Chọn cuộc trò chuyện':'Chưa có tin nhắn';select.append(blank);for(const t of threads){const opt=document.createElement('option');opt.value=t.email;opt.textContent=t.email+(t.waiting?' · '+t.waiting+' chờ trả lời':'');select.append(opt);}}if(select.value!==customer)select.value=customer;}
  controls();if(admin&&!customer)return;
  if(last){const state=await api(admin?'/admin/chat/state?email='+encodeURIComponent(customer)+'&cursor='+first:'/account/chat/state?cursor='+first);if(token!==version)return;if(state.reset){last=0;first=0;loaded=false;list.replaceChildren();older.hidden=true;}}
  const rows=await api(query(endpoint(),'after',last));if(token!==version)return;draw(rows);if(!loaded)older.hidden=rows.length<100;loaded=true;status.textContent=rows.length||last?'':'Hãy gửi câu hỏi của bạn. CSKH sẽ phản hồi tại đây.';controls();
 }catch(e){status.textContent=e.message;}finally{busy=false;}};
 older.onclick=async()=>{if(deleting)return;const token=version;older.disabled=true;try{const rows=await api(query(endpoint(),'before',first));if(token!==version)return;draw(rows,true);older.hidden=rows.length<100;}catch(e){status.textContent=e.message;}finally{older.disabled=false;}};
 input.addEventListener('input',()=>{pendingKey=null;});
 // Enter sends, Shift+Enter adds a line; Enter that confirms a Vietnamese IME composition must not send.
 input.addEventListener('keydown',e=>{if(e.key!=='Enter'||e.shiftKey||e.isComposing||e.keyCode===229)return;e.preventDefault();if(input.value.trim())send.click();});
 form.onsubmit=async e=>{e.preventDefault();if(sending||send.disabled||!input.value.trim()||(admin&&!customer))return;const token=version,path=endpoint(),body=input.value.trim();pendingKey??=key();sending=true;controls();input.disabled=true;if(select)select.disabled=true;try{await api(path,'POST',{body,requestKey:pendingKey});if(token===version){input.value='';pendingKey=null;status.textContent='Đã gửi tin nhắn.';await refresh();}}catch(err){status.textContent=err.message;}finally{sending=false;controls();input.disabled=false;if(select)select.disabled=false;input.focus();}};
 setInterval(refresh,5000);document.addEventListener('visibilitychange',()=>{if(!document.hidden)refresh();});
});
