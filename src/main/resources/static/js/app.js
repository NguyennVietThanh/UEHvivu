'use strict';
const $=(s,r=document)=>r.querySelector(s), $$=(s,r=document)=>[...r.querySelectorAll(s)];
const loginNav=$('.nav-actions a[href="/login"]');
if(loginNav){const lookup=document.createElement('a');lookup.href='/booking-lookup';lookup.className='text-link guest-lookup-link';lookup.textContent='Tra cứu đơn';loginNav.before(lookup);}
const money=n=>new Intl.NumberFormat('vi-VN',{style:'currency',currency:'VND',maximumFractionDigits:0}).format(n);
// randomUUID exists only in secure contexts (https or localhost); a phone opening the site by LAN IP over http still needs request keys.
const key=()=>crypto.randomUUID?crypto.randomUUID():'10000000-1000-4000-8000-100000000000'.replace(/[018]/g,c=>(c^crypto.getRandomValues(new Uint8Array(1))[0]&15>>c/4).toString(16));
// Traveler name fields for a group {ADULT:n,CHILD:n,INFANT:n}; typed names survive count changes.
const AGE_GROUPS=[['ADULT','Người lớn',''],['CHILD','Trẻ em',' · 2–11 tuổi'],['INFANT','Em bé',' · dưới 2 tuổi']];
function renderTravelers(box,counts){
 const typed={};$$('input[data-group]',box).forEach(i=>(typed[i.dataset.group]??=[]).push(i.value));
 $$('label',box).forEach(l=>l.remove());
 for(const [group,title,note] of AGE_GROUPS)for(let i=0;i<(counts[group]||0);i++){
  const label=document.createElement('label');label.textContent=title+' '+(i+1)+note;
  const input=document.createElement('input');Object.assign(input,{required:false,maxLength:100,autocomplete:'off',placeholder:'Có thể bổ sung sau'});input.dataset.group=group;
  input.value=typed[group]?.[i]??(group==='ADULT'&&i===0?box.dataset.firstName||'':'');
  label.append(input);box.append(label);
 }
}
// Pager for an API page {items,page,size,totalItems,totalPages}; onPage(n) loads 0-based page n.
function pageNumbers(current,total){const shown=new Set([0,total-1,current-1,current,current+1].filter(n=>n>=0&&n<total));if(total<=7)for(let n=0;n<total;n++)shown.add(n);return [...shown].sort((a,b)=>a-b);}
function renderPager(nav,data,onPage){
 nav.replaceChildren();nav.hidden=data.totalPages<=1;if(nav.hidden)return;
 const button=(label,page,current,aria)=>{const b=document.createElement('button');b.type='button';b.className=current?'current':'btn outline small';b.textContent=label;if(aria)b.setAttribute('aria-label',aria);if(current)b.setAttribute('aria-current','page');b.disabled=current||page<0||page>=data.totalPages;b.addEventListener('click',()=>onPage(page));return b;};
 const pages=document.createElement('span');pages.className='pager-pages';let previous=-1;
 for(const n of pageNumbers(data.page,data.totalPages)){
  if(n-previous===2)pages.append(button(String(previous+2),previous+1,false,'Trang '+(previous+2)));
  else if(n-previous>2){const gap=document.createElement('span');gap.className='pager-gap';gap.textContent='…';pages.append(gap);}
  const b=button(String(n+1),n,n===data.page,'Trang '+(n+1));if(n!==data.page)b.className='';pages.append(b);previous=n;
 }
 nav.append(button('← Trước',data.page-1,false),pages,button('Sau →',data.page+1,false));
}
const pageSummary=(data,noun)=>'Hiển thị '+(data.page*data.size+1)+'–'+(data.page*data.size+data.items.length)+' trong '+data.totalItems+' '+noun;
const readTravelers=box=>$$('input[data-group]',box).map(i=>({fullName:i.value.trim(),ageGroup:i.dataset.group})).filter(t=>t.fullName);
const addDays=(isoDate,days)=>{const d=new Date(isoDate+'T00:00:00Z');d.setUTCDate(d.getUTCDate()+days);return d.toISOString().slice(0,10);};
async function api(path,method='GET',body){
 const headers={'Accept':'application/json'};
 if(body!==undefined)headers['Content-Type']='application/json';
 if(method!=='GET')headers[$('meta[name="_csrf_header"]').content]=$('meta[name="_csrf"]').content;
 // Guest checkout carries the Turnstile token (one use only, so the widget is reset after each try).
 const captcha=method==='POST'&&(path==='/bookings'||path==='/bookings/cart')?$('[name="cf-turnstile-response"]')?.value:'';
 if(captcha)headers['X-Captcha-Token']=captcha;
 let response;
 try{response=await fetch('/api/v1'+path,{method,headers,credentials:'same-origin',body:body===undefined?undefined:JSON.stringify(body)});}
 catch(e){throw new Error('Không thể kết nối máy chủ. Vui lòng kiểm tra mạng và thử lại.');}
 finally{if(captcha)window.turnstile?.reset();}
 const data=await response.json().catch(()=>({}));
 if(!response.ok){
  const fallback=response.status===401?'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.':response.status===403?'Quyền truy cập hoặc phiên đã thay đổi. Hãy tải lại trang.':response.status===429?'Bạn thao tác quá nhanh. Vui lòng thử lại sau ít phút.':response.status>=500?'Hệ thống đang bận. Vui lòng thử lại sau ít phút.':'Không thể xử lý yêu cầu. Vui lòng kiểm tra thông tin.';
  const error=new Error(data.message||fallback);error.status=response.status;error.field=data.field;error.errors=data.errors||{};throw error;
 }
 if(method==='POST' && (path==='/bookings'||path==='/bookings/cart'||/^\/(admin\/)?bookings\/\d+\//.test(path))){const text=path==='/bookings'||path==='/bookings/cart'?'Đã tạo đơn và giữ chỗ. Vui lòng xem hướng dẫn thanh toán.':'Đã cập nhật đơn. Vui lòng kiểm tra trạng thái mới.';try{sessionStorage.setItem('uehvivu-feedback',JSON.stringify({text,at:Date.now()}));}catch{}}
 return data;
}
function message(el,text,error=false){if(el){el.textContent=text;el.classList.toggle('error',error);}if(text)window.UIFeedback?.show(text,error?'error':/^Đang/.test(text)?'loading':/^Đã|thành công/i.test(text)?'success':'info');}
function validationText(input){
 const v=input.validity;
 if(v.valueMissing)return input.type==='checkbox'?'Vui lòng xác nhận mục này.':'Vui lòng nhập thông tin này.';
 if(v.typeMismatch)return input.type==='email'?'Email chưa đúng định dạng.':'Thông tin chưa đúng định dạng.';
 if(v.tooShort)return `Vui lòng nhập ít nhất ${input.minLength} ký tự.`;
 if(v.tooLong)return `Vui lòng nhập không quá ${input.maxLength} ký tự.`;
 if(v.rangeUnderflow)return `Giá trị nhỏ nhất là ${input.min}.`;
 if(v.rangeOverflow)return `Giá trị lớn nhất là ${input.max}.`;
 if(v.patternMismatch)return input.type==='tel'?'Số điện thoại gồm 9–25 ký tự: chữ số, khoảng trắng, + ( ) -.':'Thông tin chưa đúng định dạng.';
 return 'Vui lòng kiểm tra lại thông tin này.';
}
function validateMatch(input){
 if(!input.dataset.match)return;
 const original=input.form?.elements[input.dataset.match];
 input.setCustomValidity(original&&input.value!==original.value?'Hai lần nhập mật khẩu không khớp.':'');
}
$$('input[type="tel"]').forEach(input=>{if(!input.pattern)input.pattern='[+0-9 ()-]{9,25}';input.title='Số điện thoại gồm 9–25 ký tự: chữ số, khoảng trắng, + ( ) -.';});
document.addEventListener('invalid',event=>{const input=event.target;if(!input.matches?.('input,select,textarea'))return;if(!input.validity.customError)input.setCustomValidity(validationText(input));input.setAttribute('aria-invalid','true');},true);
document.addEventListener('input',event=>{const input=event.target;if(!input.matches?.('input,select,textarea'))return;input.setCustomValidity('');input.removeAttribute('aria-invalid');validateMatch(input);});
$$('form').forEach(form=>{
 form.addEventListener('submit',event=>{
  $$('input:not([type="password"]):not([type="checkbox"]):not([type="radio"]),textarea',form).forEach(input=>{input.value=input.value.trim();});
  $$('[data-match]',form).forEach(validateMatch);
  if(!form.checkValidity()){event.preventDefault();form.reportValidity();}
 });
});
$$('[data-search-kind]').forEach(button=>button.addEventListener('click',()=>{$$('[data-search-kind]').forEach(b=>{b.classList.toggle('active',b===button);b.setAttribute('aria-pressed',String(b===button));});$('#search-kind').value=button.dataset.searchKind;}));
const bookingForm=$('#booking-form');
if(bookingForm){
 let revision=0,requestKey=key(),validQuote=false;
 const endInput=bookingForm.elements.endDate;
 // guests = people taking a seat or bed (adults + children); infants come on top.
 const selection=()=>{const f=bookingForm.elements,children=Number(f.children.value),s={offerId:Number(bookingForm.dataset.offerId),date:f.date.value,guests:Number(f.adults.value)+children,children,infants:Number(f.infants.value),rooms:Number(f.rooms.value)};if(endInput)s.endDate=endInput.value;return s;};
 const travelerBox=$('#traveler-fields');
 const syncTravelers=()=>{if(travelerBox){const s=selection();renderTravelers(travelerBox,{ADULT:s.guests-s.children,CHILD:s.children,INFANT:s.infants});}};
 // Rooms: keep check-out after check-in and within 14 nights whenever the check-in day moves.
 if(endInput)bookingForm.elements.date.addEventListener('change',()=>{const start=bookingForm.elements.date.value;if(!start)return;const min=addDays(start,1),max=addDays(start,14);endInput.min=min;endInput.max=max;if(!endInput.value||endInput.value<min||endInput.value>max)endInput.value=min;});
 const button=$('#book-button');
 const mobilePrice=$('#mobile-price'),mobileLabel=$('#mobile-price-label');
 const setMobilePrice=(label,value)=>{if(mobileLabel)mobileLabel.textContent=label;if(mobilePrice)mobilePrice.textContent=value;};
 async function updateQuote(){
  const current=++revision;setMobilePrice('Tổng theo lựa chọn','Đang tính giá…');$('#quote-selection').textContent='';validQuote=false;if(button)button.disabled=true;if($('#add-to-cart'))$('#add-to-cart').disabled=true;$('#quote').textContent='Đang kiểm tra lịch và giá…';$('#quote-details').replaceChildren();
  try{
   const q=await api('/quotes','POST',selection());if(current!==revision)return;
   const box=$('#quote');box.replaceChildren();
   // No schedule for that day: the answer carries no price, only the reason.
   if(!q.available&&Number(q.total)===0){box.textContent=(q.details[0]||'Chưa có lịch bán')+'. Hãy chọn ngày khác.';setMobilePrice('Chưa có lịch bán','Vui lòng đổi ngày');return;}
   const chosen=selection();
   const summary=(chosen.guests-chosen.children)+' người lớn'+(chosen.children?' · '+chosen.children+' trẻ em':'')+(chosen.infants?' · '+chosen.infants+' em bé':'')+(['COMBO','ROOM'].includes(bookingForm.dataset.kind)?' · '+chosen.rooms+' phòng':'');
   $('#quote-selection').textContent=summary;
   setMobilePrice(q.available?'Tổng cho lựa chọn của bạn':'Lựa chọn đã hết chỗ',q.available?money(q.total):'Vui lòng đổi lịch');
   const rows=q.discount>0?[['Trước ưu đãi',q.subtotal,''],['Ưu đãi',-q.discount,'']]:[];rows.push([bookingForm.dataset.kind==='ROOM'?'Tổng '+q.nights+' đêm':'Tổng cho cả nhóm',q.total,'quote-total']);
   for(const [label,value,cls] of rows){const row=document.createElement('div');row.className=cls;const name=document.createElement('span');name.textContent=label;const amount=document.createElement('strong');amount.textContent=money(value);row.append(name,amount);box.append(row);}
   const available=document.createElement('small');available.textContent=q.available?'✓ Còn chỗ cho lựa chọn này':'Hết chỗ cho lựa chọn này. Hãy đổi ngày hoặc số lượng.';box.append(available);
   for(const detail of q.details){const li=document.createElement('li');li.textContent=detail;$('#quote-details').append(li);}
   validQuote=q.available;if(button)button.disabled=!validQuote;if($('#add-to-cart'))$('#add-to-cart').disabled=!validQuote;
  }catch(e){if(current!==revision)return;$('#quote').textContent=e.message;setMobilePrice('Chưa có báo giá','Kiểm tra lựa chọn');}
 }
 ['date','endDate','adults','children','infants','rooms'].filter(name=>bookingForm.elements[name]).forEach(name=>bookingForm.elements[name].addEventListener('change',()=>{requestKey=key();syncTravelers();updateQuote();}));
 syncTravelers();
 bookingForm.addEventListener('submit',async e=>{e.preventDefault();if(!validQuote||!button||!bookingForm.reportValidity())return;button.disabled=true;message($('#booking-message'),'Đang giữ chỗ cho bạn…');try{const b=await api('/bookings','POST',{...selection(),contactName:bookingForm.elements.contactName.value,phone:bookingForm.elements.phone.value,email:bookingForm.elements.email.value,requestKey,travelers:readTravelers(travelerBox)});window.location.assign(b.viewUrl);}catch(error){message($('#booking-message'),error.message,true);button.disabled=false;}});
 $('#add-to-cart')?.addEventListener('click',()=>{if(!validQuote)return;const cart=readCart();if(cart.length>=10){message($('#cart-add-message'),'Giỏ tối đa 10 dịch vụ.',true);return;}cart.push({...selection(),lineId:key()});writeCart(cart);sessionStorage.removeItem('uehvivu-checkout-key');message($('#cart-add-message'),'Đã thêm. Mở Giỏ dịch vụ để đặt chung một đơn.');});
 updateQuote();
 // Phone shortcut to the booking form; hidden while the form itself is on screen.
 const bookBar=$('.mobile-book-bar');
 if(bookBar&&'IntersectionObserver'in window)new IntersectionObserver(([entry])=>bookBar.classList.toggle('is-hidden',entry.isIntersecting)).observe(bookingForm);
}
const order=$('#order-page');
if(order){
 const travelerEditor=$('#traveler-editor');
 if(travelerEditor){
  const box=$('#saved-traveler-fields');
  renderTravelers(box,JSON.parse(box.dataset.counts));
  travelerEditor.addEventListener('submit',async e=>{e.preventDefault();if(!travelerEditor.reportValidity())return;const button=travelerEditor.querySelector('button');button.disabled=true;try{await api('/bookings/'+order.dataset.bookingId+'/travelers','PUT',{travelers:readTravelers(box)});location.reload();}catch(err){message($('#traveler-message'),err.message,true);button.disabled=false;}});
 }
 const id=order.dataset.bookingId,guest=location.pathname.startsWith('/guest/bookings/'),orderPath=(guest?'/guest/bookings/':'/bookings/')+id;
 $('[data-transfer-report]')?.addEventListener('click',async()=>{if(await window.UIFeedback.confirm('Bạn đã hoàn tất chuyển khoản đúng số tiền và nội dung của đơn? Admin sẽ kiểm tra trước khi xác nhận.'))act(orderPath+'/transfer-reports');});
 async function act(path,body){$$('button',order).forEach(b=>b.disabled=true);message($('#order-message'),'Đang xử lý…');try{await api(path,'POST',body);location.reload();}catch(e){message($('#order-message'),e.message,true);$$('button',order).forEach(b=>b.disabled=false);}}
 $$('[data-payment]').forEach(b=>b.addEventListener('click',()=>act('/bookings/'+id+'/simulated-payments',{outcome:b.dataset.payment,eventKey:key()})));
 $('[data-cancel]')?.addEventListener('click',async()=>{if(await window.UIFeedback.confirm('Bạn muốn hủy toàn bộ đơn này? Chỗ giữ sẽ được trả lại; hoàn tiền nếu có cần đối soát.'))act(orderPath+'/cancellations');});
 const noteForm=$('#note-form');
 noteForm?.addEventListener('submit',async e=>{e.preventDefault();const button=noteForm.querySelector('button');button.disabled=true;try{await api('/admin/notes','POST',{bookingId:Number(id),body:noteForm.elements.body.value});location.reload();}catch(err){message(noteForm.querySelector('.form-message'),err.message,true);button.disabled=false;}});
 $$('[data-order-action]').forEach(b=>b.addEventListener('click',async()=>{if(await window.UIFeedback.confirm('Xác nhận bạn đã kiểm tra và muốn thực hiện thao tác này?'))act('/admin/bookings/'+id+'/'+b.dataset.orderAction,b.dataset.orderAction==='manual-payments'?{outcome:'SUCCESS',eventKey:key()}:undefined);}));
}
const admin=$('#admin-page');
// Read before the order list rewrites the URL (which drops the hash).
const initialTab=location.hash.slice(1);
if(admin){
 const msg=$('#admin-message');let resources=[],offers=[],currentId=null;
 // Sidebar entries are links (/admin#tab) so other staff pages can open a pane; here they switch panes in place.
 $$('[data-tab]').forEach(b=>b.addEventListener('click',e=>{e.preventDefault();$$('.admin-tabs > a, .admin-tabs > button').forEach(x=>{x.classList.toggle('active',x===b);if(x===b)x.setAttribute('aria-current','page');else x.removeAttribute('aria-current');});$$('[data-pane]').forEach(x=>x.hidden=x.dataset.pane!==b.dataset.tab);const dash=$('#admin-dashboard');if(dash)dash.hidden=b.dataset.tab!=='orders';history.replaceState(null,'',location.pathname+location.search+'#'+b.dataset.tab);}));
 // Customer-care staff get /admin without the catalog panes, so this part only runs when they are there.
 if($('#offer-editor')){
 const KINDS={COMBO:'Combo',TOUR:'Tour',BUS:'Xe',ROOM:'Phòng'};let offerPage=0;
 // The catalog table shows one page; `offers` holds that page, which is what the edit buttons open.
 async function loadOffers(page){
  const filter=$('#offer-filter'),p=new URLSearchParams({page});if(filter){const q=filter.elements.q.value.trim();if(q)p.set('q',q);if(filter.elements.kind.value)p.set('kind',filter.elements.kind.value);}
  const data=await api('/admin/offers?'+p);offers=data.items;offerPage=data.page;
  const body=$('#offer-rows');body.replaceChildren();
  for(const o of offers){const row=document.createElement('tr');for(const v of [o.title,destinationOptions.find(d=>d.value===o.destination)?.label||o.destination,KINDS[o.kind]||o.kind,money(o.price),o.active?'Đang bán':'Ngừng bán']){const td=document.createElement('td');td.textContent=v;row.append(td);}const td=document.createElement('td'),b=document.createElement('button');b.type='button';b.className='btn outline small';b.innerHTML='<svg class="ui-icon" aria-hidden="true" focusable="false"><use href="/images/icons.svg#edit"></use></svg><span>Chỉnh sửa</span>';b.addEventListener('click',()=>edit(o.id));td.append(b);row.append(td);body.append(row);}
  $('#offer-summary').textContent=data.totalItems?pageSummary(data,'dịch vụ'):(p.has('q')||p.has('kind')?'Không có dịch vụ phù hợp.':'Chưa có dịch vụ nào.');
  renderPager($('#offer-pager'),data,n=>loadOffers(n).catch(e=>message(msg,e.message,true)));
 }
 async function init(){try{resources=await api('/admin/resources/all');await loadOffers(0);}catch(e){message(msg,e.message,true);}}
 const ready=init(),form=$('#offer-editor');
 // Keep every admin selector in sync with the destination catalog rendered by the server.
 const destinationOptions=[...form.elements.destination.options].map(o=>({value:o.value,label:o.textContent}));
 const offerFilter=$('#offer-filter');let offerTyping;
 if(offerFilter){const reloadOffers=()=>loadOffers(0).catch(e=>message(msg,e.message,true));offerFilter.addEventListener('submit',e=>{e.preventDefault();reloadOffers();});offerFilter.elements.kind.addEventListener('change',reloadOffers);offerFilter.elements.q.addEventListener('input',()=>{clearTimeout(offerTyping);offerTyping=setTimeout(reloadOffers,350);});}
 const resourceDestination=$('#resource-form')?.elements.destination;
 const postImage=$('#post-form')?.elements.imageKey;
 for(const select of [resourceDestination,postImage])if(select){const current=select.value;select.replaceChildren(...destinationOptions.map(d=>new Option(d.label,d.value)));if(destinationOptions.some(d=>d.value===current))select.value=current;}
 // V7 catalog details are editable instead of being hidden database-only columns.
 const subtitleLabel=form.elements.subtitle.closest('label');
 const imageBox=document.createElement('div');imageBox.className='panel';imageBox.innerHTML='<label>Ảnh dịch vụ (tối đa 5 ảnh)<input type="file" multiple accept="image/jpeg,image/png" id="offer-image-file"></label><p>Chọn nhiều ảnh cùng lúc. JPG/PNG, tối đa 5 MB mỗi ảnh. Ảnh đầu tiên là ảnh đại diện. Bộ ảnh mới thay bộ cũ khi lưu; không chọn để giữ nguyên.</p><div id="offer-image-preview" class="gallery-thumbs"></div><p id="offer-image-status" role="status"></p>';subtitleLabel.before(imageBox);
 const imageInput=$('#offer-image-file'),imagePreview=$('#offer-image-preview');let previewUrls=[],imageRevision=0;
 function clearPreviews(){previewUrls.forEach(URL.revokeObjectURL);previewUrls=[];imagePreview.replaceChildren();}
 function previewImages(urls){imagePreview.replaceChildren();urls.forEach((url,i)=>{const wrap=document.createElement('figure');wrap.style.cssText='margin:0;flex:1;min-width:0';const img=document.createElement('img');img.src=url;img.alt='Ảnh '+(i+1);const caption=document.createElement('figcaption');caption.textContent=i===0?'1 · Đại diện':String(i+1);wrap.append(img,caption);imagePreview.append(wrap);});}
 imageInput.addEventListener('change',()=>{imageRevision++;clearPreviews();imageInput.setCustomValidity('');const files=[...imageInput.files];const error=files.length>5?'Chỉ được chọn tối đa 5 ảnh.':files.some(f=>f.size>5242880||!['image/jpeg','image/png'].includes(f.type))?'Mỗi ảnh phải là JPG/PNG, tối đa 5 MB.':'';if(error){imageInput.setCustomValidity(error);imageInput.reportValidity();return;}previewUrls=files.map(f=>URL.createObjectURL(f));previewImages(previewUrls);$('#offer-image-status').textContent='Đã chọn '+files.length+'/5 ảnh';});
 form.addEventListener('reset',()=>{const rev=++imageRevision;clearPreviews();imageInput.setCustomValidity('');$('#offer-image-status').textContent='';if(currentId)api('/offers/'+currentId+'/images').then(images=>{if(rev===imageRevision)previewImages(images.map(x=>x.url));}).catch(()=>{});});
 async function uploadOfferImage(id){const files=[...imageInput.files];if(!files.length)return;const body=new FormData();files.forEach(file=>body.append('files',file));const response=await fetch('/api/v1/admin/offers/'+id+'/images',{method:'POST',headers:{[$('meta[name="_csrf_header"]').content]:$('meta[name="_csrf"]').content},body});const result=await response.json().catch(()=>({}));if(!response.ok)throw new Error('Dịch vụ đã lưu nhưng bộ ảnh chưa thay đổi: '+(result.message||'Vui lòng thử lại.'));imageInput.value='';$('#offer-image-status').textContent='Đã lưu '+result.count+'/5 ảnh.';}
 const itineraryPanel=document.createElement('section');itineraryPanel.id='itinerary-editor';itineraryPanel.className='panel';itineraryPanel.hidden=true;itineraryPanel.innerHTML='<h2>Lịch trình từng ngày</h2><p>Mỗi ngày gồm tiêu đề, bữa ăn và nội dung chương trình.</p><div id="itinerary-rows"></div><div class="actions"><button type="button" id="add-itinerary" class="btn outline">+ Thêm ngày</button><button type="button" id="save-itinerary" class="btn">Lưu lịch trình</button></div>';
 $('#component-editor').after(itineraryPanel);
 const addItinerary=(day={})=>{const row=document.createElement('div');row.className='itinerary-admin-row panel';row.innerHTML='<div class="field-row"><label>Ngày<input name="dayNo" type="number" min="1" max="30" required></label><label>Tiêu đề<input name="dayTitle" maxlength="160" required></label><label>Bữa ăn<input name="meals" maxlength="60" placeholder="Sáng, trưa, tối"></label></div><label>Nội dung<textarea name="dayBody" rows="3" maxlength="2000" required></textarea></label><button type="button" class="btn danger small">Bỏ ngày</button>';row.querySelector('[name=dayNo]').value=day.dayNo||$('#itinerary-rows').children.length+1;row.querySelector('[name=dayTitle]').value=day.title||'';row.querySelector('[name=meals]').value=day.meals||'';row.querySelector('[name=dayBody]').value=day.body||'';row.querySelector('.danger').addEventListener('click',()=>row.remove());$('#itinerary-rows').append(row);};
 const loadItinerary=async()=>{itineraryPanel.hidden=!currentId;$('#itinerary-rows').replaceChildren();if(currentId)(await api('/admin/offers/'+currentId+'/itinerary')).forEach(addItinerary);};
 $('#add-itinerary').addEventListener('click',()=>addItinerary());
 $('#save-itinerary').addEventListener('click',async()=>{const button=$('#save-itinerary');button.disabled=true;try{const data=$$('.itinerary-admin-row').map(r=>({dayNo:Number($('[name=dayNo]',r).value),title:$('[name=dayTitle]',r).value,meals:$('[name=meals]',r).value,body:$('[name=dayBody]',r).value}));await api('/admin/offers/'+currentId+'/itinerary','PUT',data);message(msg,'Đã lưu lịch trình.');}catch(e){message(msg,e.message,true);}finally{button.disabled=false;msg.scrollIntoView({behavior:'smooth'});}});
 const busFieldNames=['operatorName','pickupPoint','dropoffPoint','departureTime','arrivalTime','baggagePolicy'];
 const transportPanel=$('#bus-operation-fields');
 transportPanel.querySelector('legend').textContent='Lịch xe / vận chuyển';
 transportPanel.querySelector('p').textContent='Bắt buộc đối với dịch vụ Xe. Với Combo hoặc Tour có xe đưa đón, hãy nhập đủ thông tin; nếu không có xe thì để trống toàn bộ. Giờ dùng định dạng 24 giờ.';
 function syncTransportFields(){const kind=form.elements.kind.value,hasTransport=['BUS','COMBO','TOUR'].includes(kind),required=kind==='BUS';transportPanel.hidden=!hasTransport;for(const name of busFieldNames)form.elements[name].required=required;}
 form.elements.kind.addEventListener('change',syncTransportFields);
 async function edit(id){await ready;currentId=id;form.reset();form.hidden=false;$('#component-editor').hidden=!id;$('#component-rows').replaceChildren();if(id){const o=offers.find(o=>o.id===id);for(const [name,value]of Object.entries(o)){const field=form.elements[name];if(field){if(field.type==='checkbox')field.checked=value;else field.value=value??'';}}$('#editor-title').textContent='Chỉnh sửa: '+o.title;try{const parts=await api('/admin/offers/'+id+'/components');parts.forEach(addComponent);}catch(e){message(msg,e.message,true);}}else{$('#editor-title').textContent='Thêm dịch vụ mới';form.elements.id.value='';}syncTransportFields();await loadItinerary();form.scrollIntoView({behavior:'smooth',block:'start'});}
 $('#new-offer').addEventListener('click',()=>edit(null));
 form.addEventListener('submit',async e=>{e.preventDefault();const data=Object.fromEntries(new FormData(form));delete data.id;['price','nights','discountPercent','childPercent','infantPercent'].forEach(k=>data[k]=Number(data[k]));data.active=form.elements.active.checked;const submit=$('button',form);submit.disabled=true;try{const o=await api('/admin/offers'+(currentId?'/'+currentId:''),currentId?'PUT':'POST',data);currentId=o.id;await uploadOfferImage(o.id);await loadOffers(offerPage);message(msg,'Đã lưu dịch vụ. Kiểm tra thành phần, lịch trình và lịch tồn chỗ bên dưới.');$('#component-editor').hidden=false;itineraryPanel.hidden=false;form.elements.id.value=o.id;msg.scrollIntoView({behavior:'smooth'});}catch(err){message(msg,err.message,true);msg.scrollIntoView({behavior:'smooth'});}finally{submit.disabled=false;}});
 function addComponent(part={}){
  const row=document.createElement('div');row.className='component-row';
  const label=document.createElement('label');label.textContent='Tài nguyên';const select=document.createElement('select');select.name='resourceId';
  resources.filter(r=>r.destination===form.elements.destination.value).forEach(r=>{const option=new Option(r.name+(r.kind==='ROOM'?' · '+money(r.nightlyPrice)+'/đêm':''),r.id);select.add(option);});if(part.resourceId)select.value=part.resourceId;label.append(select);row.append(label);
  for(const [name,title,value,min]of [['dayOffset','Lệch ngày',part.dayOffset??0,0],['durationDays','Số ngày / đêm',part.durationDays??1,1]]){const l=document.createElement('label');l.textContent=title;const i=document.createElement('input');Object.assign(i,{name,type:'number',min:String(min),max:'7',value:String(value),required:true});l.append(i);row.append(l);}
  const remove=document.createElement('button');remove.type='button';remove.className='btn danger small';remove.textContent='Bỏ';remove.addEventListener('click',()=>row.remove());row.append(remove);$('#component-rows').append(row);
 }
 $('#add-component').addEventListener('click',()=>addComponent());
 $('#save-components').addEventListener('click',async()=>{const button=$('#save-components');button.disabled=true;try{const data=$$('.component-row').map(r=>{const resourceId=Number($('[name=resourceId]',r).value);return {resourceId,dayOffset:Number($('[name=dayOffset]',r).value),durationDays:Number($('[name=durationDays]',r).value),basis:resources.find(x=>x.id===resourceId)?.kind==='ROOM'?'ROOM':'GUEST'};});await api('/admin/offers/'+currentId+'/components','PUT',data);message(msg,'Đã lưu các thành phần.');}catch(e){message(msg,e.message,true);}finally{button.disabled=false;msg.scrollIntoView({behavior:'smooth'});}});
 async function loadStocks(){await ready;try{const date=$('#stock-filter').elements.date.value;const stocks=await api('/admin/stocks?from='+date+'&to='+date);const body=$('#stock-rows');body.replaceChildren();for(const s of stocks){const row=document.createElement('tr');for(const v of [resources.find(r=>r.id===s.resourceId)?.name||s.resourceId,s.date,s.capacity,s.reserved,s.capacity-s.reserved]){const td=document.createElement('td');td.textContent=v;row.append(td);}body.append(row);}if(!stocks.length){const row=document.createElement('tr'),cell=document.createElement('td');cell.colSpan=5;cell.textContent='Chưa có lịch cho ngày này. Thêm công suất ở biểu mẫu phía trên.';row.append(cell);body.append(row);}}catch(e){message(msg,e.message,true);}}
 $('#stock-filter').addEventListener('submit',e=>{e.preventDefault();loadStocks();});
 $('#stock-form').addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget;try{await api('/admin/stocks','PUT',{resourceId:Number(f.elements.resourceId.value),date:f.elements.date.value,capacity:Number(f.elements.capacity.value)});message(msg,'Đã cập nhật công suất.');$('#stock-filter').elements.date.value=f.elements.date.value;await loadStocks();}catch(e){message(msg,e.message,true);}msg.scrollIntoView({behavior:'smooth'});});
  $('[data-tab="inventory"]')?.addEventListener('click',loadStocks);
 }
}


const orderFilter=$('#order-filter');
if(orderFilter){
 const LABELS={AWAITING_REVIEW:'Đã báo chuyển khoản · Chờ đối soát',PENDING_PAYMENT:'Chờ thanh toán',CONFIRMED:'Đã xác nhận',EXPIRED:'Hết hạn',CANCELLED:'Đã hủy',COMPLETED:'Hoàn thành',PENDING:'Chưa thanh toán',SUCCEEDED:'Đã thanh toán',FAILED:'Thất bại',REFUND_REQUESTED:'Chờ đối soát hoàn tiền',REFUNDED:'Đã ghi nhận hoàn tiền'};
 const body=$('#order-rows'),summary=$('#order-summary');let page=0,loadId=0,typing;
 // Filters live in the URL so reload and the back button keep the admin's view.
 const initial=new URLSearchParams(location.search);
 for(const el of orderFilter.elements)if(el.name&&initial.has(el.name)){if(el.type==='checkbox')el.checked=initial.get(el.name)==='true';else el.value=initial.get(el.name);}
 page=Math.max(0,Number(initial.get('page'))||0);
 // Phones see the orders first; the filters fold away unless the URL already carries some.
 const filterPanel=$('#order-filter-panel');if(filterPanel&&!initial.toString()&&matchMedia('(max-width:700px)').matches)filterPanel.open=false;
 function query(){const p=new URLSearchParams();for(const el of orderFilter.elements){if(!el.name)continue;if(el.type==='checkbox'){if(el.checked)p.set(el.name,'true');}else if(el.value.trim()&&!(el.tagName==='SELECT'&&el.value===el.options[0].value))p.set(el.name,el.value.trim());}if(page)p.set('page',page);return p;}
 function cell(row,...lines){const td=document.createElement('td');for(const [tag,text,cls] of lines){if(!text)continue;const e=document.createElement(tag);e.textContent=text;if(cls)e.className=cls;td.append(e);}row.append(td);return td;}
 async function loadOrders(){
  const id=++loadId,p=query();history.replaceState(null,'',p.size?'?'+p:location.pathname);
  // The CSV export takes the same filters, without the page.
  const exportLink=$('#order-export');if(exportLink){const e=new URLSearchParams(p);e.delete('page');exportLink.href='/admin/exports/bookings.csv'+(e.size?'?'+e:'');}
  summary.textContent='Đang tải đơn hàng…';body.setAttribute('aria-busy','true');
  try{
   const data=await api('/admin/bookings?'+p+'&size=15');if(id!==loadId)return;
   page=data.page;body.replaceChildren();
   for(const b of data.items){
    const row=document.createElement('tr');
    cell(row,['small',b.reference],['b',b.title],['span',b.sample?'Đơn mẫu':'','tag']);
    cell(row,['b',b.contactName],['small',b.email,'order-email'],['small',b.phone]).querySelector('.order-email')?.setAttribute('title',b.email);
    cell(row,['span',b.date.split('-').reverse().join('/')]);
    cell(row,['b',money(b.total)]);
    cell(row,['span',LABELS[b.status]||b.status,'status '+b.status],['small',b.paymentStatus==='PENDING'?'':LABELS[b.paymentStatus]||b.paymentStatus]);
    const td=document.createElement('td'),link=document.createElement('a');link.className='text-link';link.href='/admin/bookings/'+b.id;link.textContent='Mở đơn';td.append(link);row.append(td);
    body.append(row);
   }
   if(!data.items.length){const row=document.createElement('tr'),td=document.createElement('td');td.colSpan=6;td.className='empty-cell';td.textContent='Không có đơn phù hợp. Thử bỏ bớt điều kiện lọc.';row.append(td);body.append(row);}
   summary.textContent=data.totalItems?pageSummary(data,'đơn'):'Không có đơn nào';
   renderPager($('#order-pager'),data,n=>{page=n;loadOrders();summary.scrollIntoView({block:'nearest'});});
  }catch(e){if(id===loadId)summary.textContent=e.message;}finally{if(id===loadId)body.removeAttribute('aria-busy');}
 }
 const reload=()=>{page=0;loadOrders();};
 orderFilter.addEventListener('submit',e=>{e.preventDefault();clearTimeout(typing);reload();});
 orderFilter.addEventListener('reset',()=>setTimeout(reload));
 orderFilter.addEventListener('change',e=>{if(e.target.name!=='q')reload();});
 orderFilter.elements.q.addEventListener('input',()=>{clearTimeout(typing);typing=setTimeout(reload,350);});
 loadOrders();
}

const rateForm=$('#rate-form');
if(rateForm){
 const WEEKDAYS=['Chủ nhật','Thứ Hai','Thứ Ba','Thứ Tư','Thứ Năm','Thứ Sáu','Thứ Bảy'],f=rateForm.elements,status=$('#admin-message'),rows=$('#rate-rows');
 const pager=$('#rate-pager'),summary=$('#rate-summary');let ratePage=0;
 function emptyRow(text){const row=document.createElement('tr'),td=document.createElement('td');td.colSpan=2;td.className='empty-cell';td.textContent=text;row.append(td);rows.replaceChildren(row);summary.textContent='';pager.hidden=true;}
 async function loadRates(){
  if(!f.resourceId.value){emptyRow('Chưa có tài nguyên phòng. Tạo ở tab Tài nguyên.');return;}
  try{
   const data=await api('/admin/room-rates?resourceId='+f.resourceId.value+'&from='+f.from.value+'&to='+f.to.value+'&page='+ratePage);ratePage=data.page;
   if(!data.items.length){emptyRow('Không có giá riêng trong khoảng này; mọi đêm dùng giá mặc định.');return;}
   rows.replaceChildren();
   for(const r of data.items){const row=document.createElement('tr');for(const v of [WEEKDAYS[new Date(r.date+'T00:00:00Z').getUTCDay()]+' '+r.date.split('-').reverse().join('/'),money(r.price)]){const td=document.createElement('td');td.textContent=v;row.append(td);}rows.append(row);}
   summary.textContent=pageSummary(data,'đêm có giá riêng');
   renderPager(pager,data,n=>{ratePage=n;loadRates();});
  }catch(e){emptyRow(e.message);}
 }
 rateForm.addEventListener('submit',async e=>{
  e.preventDefault();const button=$('button',rateForm),clear=f.price.value==='';
  const weekdays=$$('input[name=weekday]:checked',rateForm).map(i=>Number(i.value));
  if(!weekdays.length){message(status,'Chọn ít nhất một ngày trong tuần.',true);status.scrollIntoView({behavior:'smooth'});return;}
  button.disabled=true;
  try{const r=await api('/admin/room-rates','PUT',{resourceId:Number(f.resourceId.value),from:f.from.value,to:f.to.value,price:clear?null:Number(f.price.value),weekdays});message(status,(clear?'Đã xóa giá riêng của ':'Đã đặt giá cho ')+r.updated+' đêm.');await loadRates();}
  catch(err){message(status,err.message,true);}finally{button.disabled=false;status.scrollIntoView({behavior:'smooth'});}
 });
 ['resourceId','from','to'].forEach(n=>f[n].addEventListener('change',()=>{ratePage=0;loadRates();}));
 $('[data-tab="inventory"]')?.addEventListener('click',loadRates);
}

const postForm=$('#post-form');
if(postForm){
 const faqForm=$('#faq-form'),status=$('#admin-message');let posts=[],faqs=[],postPage=0,faqPage=0,faqTotal=0;
 const day=iso=>iso?iso.slice(8,10)+'/'+iso.slice(5,7)+'/'+iso.slice(0,4):'—';
 function row(cells,onEdit){const tr=document.createElement('tr');for(const c of cells){const td=document.createElement('td');td.textContent=c;tr.append(td);}const td=document.createElement('td'),b=document.createElement('button');b.type='button';b.className='btn outline small';b.textContent='Sửa';b.addEventListener('click',onEdit);td.append(b);tr.append(td);return tr;}
 async function loadPosts(){
  const data=await api('/admin/posts?page='+postPage);posts=data.items;postPage=data.page;
  $('#post-rows').replaceChildren(...posts.map(p=>row([p.title,p.published?'Đã xuất bản':'Bản nháp',day(p.updatedAt)],()=>openPost(p))));
  $('#post-summary').textContent=data.totalItems?pageSummary(data,'bài viết'):'Chưa có bài viết nào.';
  renderPager($('#post-pager'),data,n=>{postPage=n;loadPosts().catch(e=>message(status,e.message,true));});
 }
 async function loadFaqs(){
  const data=await api('/admin/faqs?page='+faqPage);faqs=data.items;faqPage=data.page;faqTotal=data.totalItems;
  $('#faq-rows').replaceChildren(...faqs.map(f=>row([String(f.sortOrder),f.question,f.published?'Hiển thị':'Đang ẩn'],()=>openFaq(f))));
  $('#faq-summary').textContent=data.totalItems?pageSummary(data,'câu hỏi'):'Chưa có câu hỏi nào.';
  renderPager($('#faq-pager'),data,n=>{faqPage=n;loadFaqs().catch(e=>message(status,e.message,true));});
 }
 async function loadContent(){try{await Promise.all([loadPosts(),loadFaqs()]);}catch(e){message(status,e.message,true);}}
 function fill(form,data){form.reset();for(const [name,value]of Object.entries(data)){const el=form.elements[name];if(!el)continue;if(el.type==='checkbox')el.checked=!!value;else el.value=value??'';}form.hidden=false;form.scrollIntoView({behavior:'smooth',block:'start'});}
 function openPost(p){fill(postForm,p||{id:'',imageKey:'dalat',published:false});$('#post-form-title').textContent=p?'Sửa: '+p.title:'Bài viết mới';$('#delete-post').hidden=!p;}
 function openFaq(f){fill(faqForm,f||{id:'',sortOrder:(faqTotal+1)*10,published:true});$('#faq-form-title').textContent=f?'Sửa câu hỏi':'Câu hỏi mới';$('#delete-faq').hidden=!f;}
 async function save(form,path,data){const button=$('button',form);button.disabled=true;try{const id=form.elements.id.value;await api(path+(id?'/'+id:''),id?'PUT':'POST',data);form.hidden=true;message(status,'Đã lưu.');await loadContent();}catch(e){message(status,e.message,true);}finally{button.disabled=false;status.scrollIntoView({behavior:'smooth'});}}
 async function remove(form,path,label){if(!await window.UIFeedback.confirm('Xóa '+label+'? Không thể hoàn tác.'))return;try{await api(path+'/'+form.elements.id.value,'DELETE');form.hidden=true;message(status,'Đã xóa.');await loadContent();}catch(e){message(status,e.message,true);}status.scrollIntoView({behavior:'smooth'});}
 postForm.addEventListener('submit',e=>{e.preventDefault();const f=postForm.elements;save(postForm,'/admin/posts',{title:f.title.value,slug:f.slug.value,summary:f.summary.value,body:f.body.value,imageKey:f.imageKey.value,published:f.published.checked});});
 faqForm.addEventListener('submit',e=>{e.preventDefault();const f=faqForm.elements;save(faqForm,'/admin/faqs',{question:f.question.value,answer:f.answer.value,sortOrder:Number(f.sortOrder.value),published:f.published.checked});});
 $('#new-post').addEventListener('click',()=>openPost(null));$('#new-faq').addEventListener('click',()=>openFaq(null));
 $('#delete-post').addEventListener('click',()=>remove(postForm,'/admin/posts','bài viết này'));$('#delete-faq').addEventListener('click',()=>remove(faqForm,'/admin/faqs','câu hỏi này'));
 $('[data-tab="content"]').addEventListener('click',loadContent);
}
if(admin&&initialTab)$('[data-tab="'+CSS.escape(initialTab)+'"]')?.click();

// Only selections are stored locally. Prices, contact data and availability are server-owned.
function readCart(){try{const raw=JSON.parse(localStorage.getItem('uehvivu-cart')||'[]');return Array.isArray(raw)?raw.filter(x=>x&&Number.isInteger(x.offerId)&&typeof x.date==='string'&&(x.endDate===undefined||typeof x.endDate==='string')&&Number.isInteger(x.guests)&&Number.isInteger(x.rooms)).map(x=>({...x,children:Number.isInteger(x.children)?x.children:0,infants:Number.isInteger(x.infants)?x.infants:0})).slice(0,10):[];}catch{return [];}}
function writeCart(items){localStorage.setItem('uehvivu-cart',JSON.stringify(items));$$('[data-cart-count]').forEach(e=>e.textContent=items.length?String(items.length):'');}
writeCart(readCart());
// Staff "chat" entries (sidebar, dashboard) open the floating chat inbox that chat.js builds.
document.addEventListener('click',e=>{if(e.target.closest('[data-open-chat]'))$('.floating-support-chat')?.click();});
// Staff lock or unlock a customer account from the customer page.
$('[data-customer-lock]')?.addEventListener('click',async e=>{const b=e.currentTarget,locked=b.dataset.customerLock==='true';if(!await window.UIFeedback.confirm(locked?'Khóa tài khoản này? Khách sẽ bị đăng xuất và không đăng nhập được cho tới khi mở khóa.':'Mở khóa tài khoản này để khách đăng nhập lại?'))return;b.disabled=true;try{await api('/admin/customers/'+$('#customer-page').dataset.customerId,'PATCH',{locked});location.reload();}catch(err){message($('#customer-message'),err.message,true);b.disabled=false;}});
// Sticky top bars get a shadow once the page has scrolled under them.
$$('.header,.admin-topbar').forEach(bar=>{const update=()=>bar.classList.toggle('is-scrolled',window.scrollY>4);window.addEventListener('scroll',update,{passive:true});update();});
if($('#cart-page')){
 let cart=readCart(),revision=0,checkoutKey=sessionStorage.getItem('uehvivu-checkout-key')||key();sessionStorage.setItem('uehvivu-checkout-key',checkoutKey);
 const submit=$('#cart-submit'),travelersBox=$('#cart-travelers');
 const selectionOf=({offerId,date,endDate,guests,children,infants,rooms})=>({offerId,date,endDate,guests,children,infants,rooms});
 async function renderCart(){const rev=++revision;if(submit)submit.disabled=true;const list=$('#cart-items');list.replaceChildren();$('#cart-total').textContent='Đang tính lại giá…';
  $('#cart-page').classList.toggle('is-empty',!cart.length);
  if(!cart.length){const empty=document.createElement('div');empty.className='empty-state';empty.innerHTML='<span>◎</span><h2>Giỏ dịch vụ đang trống</h2><p>Thêm tour, xe hoặc phòng từ trang chi tiết để đặt chung trong một đơn.</p><a class="btn" href="/explore">Khám phá hành trình ↗</a>';list.append(empty);$('#cart-total').textContent='Chưa có dịch vụ';return;}
  for(const [index,item]of cart.entries()){const box=document.createElement('article');box.className='panel';const h=document.createElement('h3');h.textContent='Dịch vụ #'+item.offerId;box.append(h);const controls=document.createElement('div');controls.className='field-row';const fields=[['date',item.endDate?'Nhận phòng':'Ngày bắt đầu','date','',''],...(item.endDate?[['endDate','Trả phòng','date','','']]:[]),['adults','Người lớn','number','1','20'],['children','Trẻ em','number','0','19'],['infants','Em bé','number','0','10'],['rooms','Phòng','number','1','10']];for(const [name,title,type,min,max]of fields){const label=document.createElement('label');label.textContent=title;const input=document.createElement('input');Object.assign(input,{type,value:String(name==='adults'?item.guests-item.children:item[name]),min,max});input.addEventListener('change',()=>{const v=type==='number'?Number(input.value):input.value;if(name==='adults')item.guests=v+item.children;else if(name==='children'){item.guests+=v-item.children;item.children=v;}else item[name]=v;if(name==='date'&&item.endDate&&item.endDate<=item.date)item.endDate=addDays(item.date,1);changed();});label.append(input);controls.append(label);}box.append(controls);const price=document.createElement('p');price.className='cart-line-total';price.dataset.priceIndex=index;price.textContent='Đang tính giá…';box.append(price);const remove=document.createElement('button');remove.type='button';remove.className='btn danger small';remove.textContent='Bỏ dịch vụ';remove.addEventListener('click',()=>{cart.splice(index,1);changed();});box.append(remove);list.append(box);try{const offer=await api('/offers/'+item.offerId);if(rev!==revision)return;h.textContent=offer.title;}catch(e){h.textContent=e.message;}}
  // One traveler list for the whole group: as many of each age group as the largest line needs.
  if(travelersBox)renderTravelers(travelersBox,{ADULT:Math.max(...cart.map(i=>i.guests-i.children)),CHILD:Math.max(...cart.map(i=>i.children)),INFANT:Math.max(...cart.map(i=>i.infants))});
  try{const q=await api('/cart-quotes','POST',{items:cart.map(selectionOf)});if(rev!==revision)return;$('#cart-total').textContent='Tổng cả đơn: '+money(q.total)+(q.available?' · Đủ chỗ':' · Tổng số lượng vượt chỗ còn lại');q.items.forEach((x,index)=>{$('[data-price-index="'+index+'"]').textContent='Tạm tính: '+money(x.total)+(cart[index].endDate?' · '+x.nights+' đêm':'');});if(submit)submit.disabled=!q.available;}catch(e){if(rev===revision)$('#cart-total').textContent=e.message;}
 }
 function changed(){writeCart(cart);checkoutKey=key();sessionStorage.setItem('uehvivu-checkout-key',checkoutKey);renderCart();}
 $('#cart-checkout').addEventListener('submit',async e=>{e.preventDefault();if(!submit||submit.disabled)return;submit.disabled=true;const f=e.currentTarget;message($('#cart-message'),'Đang giữ chỗ cho toàn bộ đơn…');try{const b=await api('/bookings/cart','POST',{items:cart.map(selectionOf),contactName:f.elements.contactName.value,phone:f.elements.phone.value,email:f.elements.email.value,requestKey:checkoutKey,travelers:readTravelers(travelersBox)});writeCart([]);sessionStorage.removeItem('uehvivu-checkout-key');location.assign(b.viewUrl);}catch(e){message($('#cart-message'),e.message,true);submit.disabled=false;}});renderCart();
}

if($('#resource-form')){
 let availableResources=[];const form=$('#resource-form'),status=$('#admin-message');
 let resourcePage=0;
 // The table shows one page; the schedule forms' drop-downs still list every resource.
 async function refresh(){const [data,all]=await Promise.all([api('/admin/resources?page='+resourcePage),api('/admin/resources/all')]);availableResources=all;resourcePage=data.page;$('#resource-summary').textContent=data.totalItems?pageSummary(data,'tài nguyên'):'';renderPager($('#resource-pager'),data,n=>{resourcePage=n;refresh().catch(e=>message(status,e.message,true));});const body=$('#resource-table');body.replaceChildren();for(const r of data.items){const row=document.createElement('tr');for(const value of [r.name,r.kind+' / '+r.destination,r.capacityPerUnit,money(r.nightlyPrice)]){const td=document.createElement('td');td.textContent=value;row.append(td);}const td=document.createElement('td'),button=document.createElement('button');button.className='btn outline small';button.textContent='Sửa';button.addEventListener('click',()=>open(r));td.append(button);row.append(td);body.append(row);}for(const target of ['#stock-form','#range-form']){const select=$(target).elements.resourceId;const current=select.value;select.replaceChildren();availableResources.forEach(r=>select.add(new Option(r.name,r.id)));if(current)select.value=current;}}
 function open(r){form.reset();form.hidden=false;form.elements.kind.disabled=!!r;form.elements.destination.disabled=!!r;form.elements.id.value=r?.id||'';if(r)for(const [name,value]of Object.entries(r))if(form.elements[name])form.elements[name].value=value;form.scrollIntoView({behavior:'smooth'});}
 $('#new-resource').addEventListener('click',()=>open(null));
 form.addEventListener('submit',async e=>{e.preventDefault();const id=form.elements.id.value;const input={name:form.elements.name.value,kind:form.elements.kind.value,destination:form.elements.destination.value,capacityPerUnit:Number(form.elements.capacityPerUnit.value),nightlyPrice:Number(form.elements.nightlyPrice.value)};const button=$('button',form);button.disabled=true;try{await api('/admin/resources'+(id?'/'+id:''),id?'PUT':'POST',input);await refresh();form.hidden=true;message(status,'Đã lưu tài nguyên. Mở lịch tồn chỗ trước khi gắn vào dịch vụ. Tải lại trang để cập nhật bộ chọn thành phần.');}catch(e){message(status,e.message,true);}finally{button.disabled=false;status.scrollIntoView({behavior:'smooth'});}});
 $('#range-form').addEventListener('submit',async e=>{e.preventDefault();const form=e.currentTarget,button=$('button',form);button.disabled=true;try{const result=await api('/admin/stock-ranges','PUT',{resourceId:Number(form.elements.resourceId.value),from:form.elements.from.value,to:form.elements.to.value,capacity:Number(form.elements.capacity.value)});message(status,'Đã cập nhật '+result.updated+' ngày. Dùng mục xem tồn chỗ để kiểm tra từng ngày.');}catch(e){message(status,e.message,true);}finally{button.disabled=false;status.scrollIntoView({behavior:'smooth'});}});
 refresh().catch(e=>message(status,e.message,true));
}

// Decorate dynamically loaded admin actions without changing their labels or handlers.
if(admin){
 const decorate=root=>{for(const b of root.querySelectorAll('button.btn')){
  if(b.querySelector('svg'))continue;
  const label=b.textContent.trim();const name=label==='Sửa'?'edit':label==='Bỏ'?'trash':null;
  if(!name)continue;
  const svg=document.createElementNS('http://www.w3.org/2000/svg','svg');svg.classList.add('ui-icon');svg.setAttribute('aria-hidden','true');svg.setAttribute('focusable','false');
  const use=document.createElementNS('http://www.w3.org/2000/svg','use');use.setAttribute('href','/images/icons.svg#'+name);svg.append(use);b.prepend(svg);
 }};
 decorate(admin);
 new MutationObserver(records=>{for(const record of records)for(const node of record.addedNodes)if(node.nodeType===1&&node.querySelectorAll)decorate(node.parentElement||node);}).observe(admin,{childList:true,subtree:true});
}

// Native details supports keyboard opening; Escape and outside clicks close it.
const accountDropdown=$('.account-dropdown');
if(accountDropdown){
 document.addEventListener('click',e=>{if(!accountDropdown.contains(e.target))accountDropdown.open=false;});
 accountDropdown.addEventListener('keydown',e=>{if(e.key==='Escape'&&accountDropdown.open){accountDropdown.open=false;$('summary',accountDropdown).focus();}});
 accountDropdown.addEventListener('focusout',e=>{if(e.relatedTarget&&!accountDropdown.contains(e.relatedTarget))accountDropdown.open=false;});
}

// Accessible, auto-playing destination banner.
const bannerCarousel=document.querySelector('[data-banner-carousel]');
if(bannerCarousel){
 const slides=[...bannerCarousel.querySelectorAll('.package-hero-photo')];
 const dots=[...bannerCarousel.querySelectorAll('[data-banner-dot]')];
 let current=0,timer;
 // Slides after the first stay unloaded until the page has loaded, then each is fetched one step before it shows.
 const fetchSlide=img=>{if(img.dataset.src){img.srcset=img.dataset.srcset;img.src=img.dataset.src;delete img.dataset.src;delete img.dataset.srcset;}};
 const fetchNext=()=>fetchSlide(slides[(current+1)%slides.length]);
 window.addEventListener('load',fetchNext);
 const show=index=>{current=(index+slides.length)%slides.length;fetchSlide(slides[current]);if(document.readyState==='complete')fetchNext();slides.forEach((slide,i)=>slide.classList.toggle('is-active',i===current));dots.forEach((dot,i)=>{dot.classList.toggle('is-active',i===current);dot.setAttribute('aria-current',i===current?'true':'false');});};
 const play=()=>{clearInterval(timer);if(!window.matchMedia('(prefers-reduced-motion: reduce)').matches)timer=setInterval(()=>show(current+1),5000);};
 bannerCarousel.querySelector('[data-banner-prev]')?.addEventListener('click',()=>{show(current-1);play();});
 bannerCarousel.querySelector('[data-banner-next]')?.addEventListener('click',()=>{show(current+1);play();});
 dots.forEach((dot,i)=>dot.addEventListener('click',()=>{show(i);play();}));
 bannerCarousel.addEventListener('mouseenter',()=>clearInterval(timer));
 bannerCarousel.addEventListener('mouseleave',play);
 bannerCarousel.addEventListener('focusin',()=>clearInterval(timer));
 bannerCarousel.addEventListener('focusout',play);
 show(0);play();
}
// Staff accounts: a one-time password is shown once; "Xong" reloads the list.
if($('#staff-page')){
 const msg=$('#staff-message'),box=$('#staff-password');
 const reveal=(password,who)=>{$('#staff-password-for').textContent='Mật khẩu tạm của '+who+':';$('#staff-password-value').textContent=password;box.hidden=false;box.scrollIntoView({behavior:'smooth',block:'center'});};
 $('#staff-password-copy').addEventListener('click',async()=>{try{await navigator.clipboard.writeText($('#staff-password-value').textContent);window.UIFeedback.show('Đã sao chép mật khẩu tạm.','success');}catch{window.UIFeedback.show('Không sao chép tự động được, hãy bôi đen mật khẩu để sao chép.','warning');}});
 $('#staff-password-done').addEventListener('click',()=>location.reload());
 $('#staff-form').addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget,button=$('button',f);button.disabled=true;
  try{const r=await api('/admin/staff','POST',{fullName:f.elements.fullName.value,email:f.elements.email.value,phone:f.elements.phone.value,role:f.elements.role.value});reveal(r.password,f.elements.fullName.value.trim()+' ('+f.elements.email.value.trim().toLowerCase()+')');f.reset();message(msg,'Đã tạo tài khoản.');}
  catch(err){message(msg,err.message,true);}finally{button.disabled=false;}});
 $$('[data-staff-reset]').forEach(b=>b.addEventListener('click',async()=>{if(!await window.UIFeedback.confirm('Đặt lại mật khẩu cho '+b.dataset.staffName+'? Mật khẩu cũ hết hiệu lực và người này bị đăng xuất ngay.'))return;b.disabled=true;
  try{reveal((await api('/admin/staff/'+b.dataset.staffReset+'/password-resets','POST')).password,b.dataset.staffName);}catch(err){message(msg,err.message,true);}finally{b.disabled=false;}}));
 $$('[data-staff-lock]').forEach(b=>b.addEventListener('click',async()=>{const locked=b.dataset.locked==='true';if(!await window.UIFeedback.confirm(locked?'Khóa tài khoản của '+b.dataset.staffName+'? Người này bị đăng xuất ngay và không đăng nhập được nữa.':'Mở khóa tài khoản của '+b.dataset.staffName+'?'))return;b.disabled=true;
  try{await api('/admin/staff/'+b.dataset.staffLock,'PATCH',{locked});location.reload();}catch(err){message(msg,err.message,true);b.disabled=false;}}));
}
// The action log filters apply as soon as one is picked.
$$('.activity-filter select').forEach(s=>s.addEventListener('change',()=>s.form.requestSubmit()));
// "Sao chép" buttons copy their data-copy value (order code, access code, bank details).
document.addEventListener('click',async e=>{const b=e.target.closest('[data-copy]');if(!b)return;
 try{await navigator.clipboard.writeText(b.dataset.copy);const label=b.textContent;b.textContent='Đã chép';b.classList.add('is-done');setTimeout(()=>{b.textContent=label;b.classList.remove('is-done');},1600);}
 catch{window.UIFeedback?.show('Không sao chép tự động được, hãy bôi đen để sao chép.','warning');}});
$$('[data-print]').forEach(b=>b.addEventListener('click',()=>window.print()));
// Time left to pay for a held booking; at zero the page reloads to show it expired.
$$('[data-countdown]').forEach(el=>{const end=Number(el.dataset.countdown);
 const tick=()=>{const left=Math.max(0,end-Date.now()),m=Math.floor(left/60000),s=Math.floor(left/1000)%60;el.textContent=left?'Còn '+m+':'+String(s).padStart(2,'0'):'Hết giờ giữ chỗ';el.classList.toggle('is-low',left<180000);if(!left){clearInterval(timer);setTimeout(()=>location.reload(),1500);}};
 const timer=setInterval(tick,1000);tick();});
