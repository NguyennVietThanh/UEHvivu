'use strict';
(async()=>{
 const form=document.querySelector('#booking-form'),box=document.querySelector('.detail-image');if(!form||!box)return;
 try{
 const response=await fetch('/api/v1/offers/'+form.dataset.offerId+'/images');if(!response.ok)return;const images=await response.json();if(!images.length)return;
 let index=0;const main=box.querySelector('img');const thumbs=document.createElement('div');thumbs.className='gallery-thumbs';box.after(thumbs);
 const originalAlt=main.alt;const credit=document.createElement('p');credit.className='gallery-credit';thumbs.after(credit);
 const controls=document.createElement('div');controls.className='gallery-controls';const count=document.createElement('span');count.setAttribute('aria-live','polite');
 const button=(label,text,fn)=>{const b=document.createElement('button');b.type='button';b.textContent=text;b.setAttribute('aria-label',label);b.onclick=fn;return b;};
 const dialog=document.createElement('dialog');dialog.className='gallery-lightbox';dialog.setAttribute('aria-label','Xem ảnh dịch vụ');const large=document.createElement('img');const close=button('Đóng ảnh','×',()=>dialog.close());dialog.append(close,large,button('Ảnh trước','←',()=>select(index-1)),button('Ảnh tiếp theo','→',()=>select(index+1)));document.body.append(dialog);
 function select(n){index=(n+images.length)%images.length;const item=images[index];main.src=item.url;main.alt=item.caption||originalAlt;large.src=main.src;large.alt=main.alt;credit.replaceChildren();if(item.source){credit.append(document.createTextNode((item.caption||'')+' • '+item.artist+' • '));for(const [label,url] of [['Nguồn ảnh',item.source],[item.license,item.licenseUrl]]){if(!url||!/^https?:\/\//.test(url))continue;const link=document.createElement('a');link.href=url;link.textContent=label;link.target='_blank';link.rel='noopener noreferrer';credit.append(link,document.createTextNode(' '));}}count.textContent=(index+1)+' / '+images.length;[...thumbs.children].forEach((b,i)=>b.setAttribute('aria-pressed',String(i===index)));}
 images.forEach((item,i)=>{const b=button('Xem ảnh '+(i+1),'',()=>select(i));const img=document.createElement('img');img.src=item.thumb||item.url;img.alt='';img.loading='lazy';b.append(img);thumbs.append(b);});
 const open=button('Phóng to ảnh dịch vụ','⤢ Phóng to',()=>{dialog.showModal();close.focus();});controls.append(button('Ảnh trước','←',()=>select(index-1)),count,button('Ảnh tiếp theo','→',()=>select(index+1)),open);box.append(controls);
 dialog.addEventListener('close',()=>open.focus());dialog.addEventListener('keydown',e=>{if(e.key==='ArrowLeft'){e.preventDefault();select(index-1);}if(e.key==='ArrowRight'){e.preventDefault();select(index+1);}});
 for(const target of [main,large]){let start;target.addEventListener('touchstart',e=>start=e.changedTouches[0].clientX,{passive:true});target.addEventListener('touchend',e=>{const dx=e.changedTouches[0].clientX-start;if(Math.abs(dx)>50)select(index+(dx<0?1:-1));},{passive:true});}
 main.style.cursor='zoom-in';main.addEventListener('click',()=>{dialog.showModal();close.focus();});select(0);
 }catch(e){console.warn('Không tải được bộ ảnh dịch vụ.');}
})();
