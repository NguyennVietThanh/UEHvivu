const {test}=require('node:test');
const assert=require('node:assert/strict');
const vm=require('node:vm');
const fs=require('node:fs');
const path=require('node:path');
const app=fs.readFileSync(path.join(__dirname,'../src/main/resources/static/js/app.js'),'utf8');
const block=app.slice(app.indexOf("const bookingForm="),app.indexOf("const order="));
function setup(){
 const element=()=>({textContent:'',disabled:false,children:[],listeners:{},classList:{toggle(){}},append(...items){this.children.push(...items)},replaceChildren(){this.children=[];this.textContent=''},addEventListener(type,fn){this.listeners[type]=fn}});
 const nodes=Object.fromEntries(['#booking-form','#book-button','#add-to-cart','#quote','#quote-details','#quote-selection','#mobile-price','#mobile-price-label'].map(s=>[s,element()]));
 const form=nodes['#booking-form'];form.dataset={offerId:'1',kind:'COMBO'};
 form.elements=Object.fromEntries(Object.entries({date:'2026-11-02',adults:'2',children:'0',infants:'0',rooms:'1'}).map(([name,value])=>[name,Object.assign(element(),{value})]));
 const pending=[];
 vm.runInNewContext(block,{$:s=>nodes[s]||null,document:{createElement:element},window:{},key:()=> 'test-key',money:n=>String(n),api:()=>new Promise((resolve,reject)=>pending.push({resolve,reject}))});
 return {nodes,form,pending,change(value){form.elements.adults.value=String(value);form.elements.adults.listeners.change();}};
}
const tick=()=>new Promise(resolve=>setImmediate(resolve));
const quote=(total,available=true)=>({total,available,subtotal:total,discount:0,nights:2,details:['Tour + xe + phòng']});
test('mobile total follows server quote and group selection',async()=>{
 const t=setup();t.pending[0].resolve(quote(2833600));await tick();
 assert.equal(t.nodes['#mobile-price'].textContent,'2833600');
 assert.equal(t.nodes['#quote-selection'].textContent,'2 người lớn · 1 phòng');
 assert.equal(t.nodes['#add-to-cart'].disabled,false);
 t.change(4);assert.equal(t.nodes['#mobile-price'].textContent,'Đang tính giá…');assert.equal(t.nodes['#add-to-cart'].disabled,true);
 t.pending[1].resolve(quote(5000000));await tick();assert.equal(t.nodes['#mobile-price'].textContent,'5000000');
});
test('late response cannot overwrite the latest selection',async()=>{
 const t=setup();t.change(3);t.pending[1].resolve(quote(4000000));await tick();t.pending[0].resolve(quote(2833600));await tick();
 assert.equal(t.nodes['#mobile-price'].textContent,'4000000');
});
test('unavailable and failed quotes never retain a bookable price',async()=>{
 const t=setup();t.pending[0].resolve(quote(2833600,false));await tick();
 assert.equal(t.nodes['#mobile-price'].textContent,'Vui lòng đổi lịch');assert.equal(t.nodes['#add-to-cart'].disabled,true);
 t.change(3);t.pending[1].reject(new Error('Không đủ phòng'));await tick();
 assert.equal(t.nodes['#mobile-price'].textContent,'Kiểm tra lựa chọn');assert.equal(t.nodes['#quote'].textContent,'Không đủ phòng');assert.equal(t.nodes['#book-button'].disabled,true);
});
