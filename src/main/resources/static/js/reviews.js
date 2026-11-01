'use strict';
// Customer reviews on the booking page; staff hide/restore buttons on the service page. Uses api() and message() from app.js.
document.querySelectorAll('[data-review-form]').forEach(form=>{
 const status=form.querySelector('.form-message'),button=form.querySelector('button[type=submit]');
 form.addEventListener('submit',async e=>{
  e.preventDefault();
  const rating=form.querySelector('input[name=rating]:checked');
  if(!rating){message(status,'Vui lòng chọn số sao.',true);return;}
  button.disabled=true;
  try{
   await api('/account/reviews','POST',{bookingId:Number(document.querySelector('#order-page').dataset.bookingId),offerId:Number(form.dataset.offerId),rating:Number(rating.value),body:form.elements.body.value});
   button.textContent='Cập nhật đánh giá';message(status,'Đã lưu đánh giá. Cảm ơn bạn đã chia sẻ!');
  }catch(err){message(status,err.message,true);}
  finally{button.disabled=false;}
 });
});
document.querySelectorAll('[data-review-id]').forEach(button=>button.addEventListener('click',async()=>{
 const hidden=button.dataset.hidden!=='true';button.disabled=true;
 try{
  await api('/admin/reviews/'+button.dataset.reviewId,'PATCH',{hidden});
  // Service pages list reviews as <li>; the staff review table uses <tr> with shorter labels.
  const row=button.closest('li,tr'),short=row.tagName==='TR';
  button.dataset.hidden=String(hidden);button.textContent=hidden?(short?'Hiện lại':'Hiện lại đánh giá'):(short?'Ẩn':'Ẩn đánh giá');row.classList.toggle('is-hidden',hidden);
  message(null,hidden?'Đã ẩn đánh giá khỏi khách xem.':'Đã hiện lại đánh giá.');
 }catch(err){message(null,err.message,true);}
 finally{button.disabled=false;}
}));
