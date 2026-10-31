'use strict';
(() => {
 const eye='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z"/><circle cx="12" cy="12" r="3"/></svg>';
 const eyeOff='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m3 3 18 18M10.6 5.1 12 5c6.5 0 10 7 10 7a19 19 0 0 1-3.1 3.9M6.1 6.1A20 20 0 0 0 2 12s3.5 7 10 7a11 11 0 0 0 5-1.2M9.9 9.9a3 3 0 0 0 4.2 4.2"/></svg>';
 document.querySelectorAll('input[type="password"]').forEach(input => {
  if(input.closest('.password-field'))return;
  const wrapper=document.createElement('span');wrapper.className='password-field';
  input.before(wrapper);wrapper.append(input);
  const button=document.createElement('button');button.type='button';button.className='password-toggle';
  const update=()=>{const visible=input.type==='text';button.innerHTML=visible?eyeOff:eye;button.setAttribute('aria-label',visible?'Ẩn mật khẩu':'Hiện mật khẩu');button.setAttribute('aria-pressed',String(visible));button.title=visible?'Ẩn mật khẩu':'Hiện mật khẩu';};
  button.addEventListener('click',event=>{event.preventDefault();input.type=input.type==='password'?'text':'password';update();});
  input.form?.addEventListener('reset',()=>{input.type='password';update();});
  wrapper.append(button);update();
 });
})();
