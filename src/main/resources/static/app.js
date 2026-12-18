const $ = selector => document.querySelector(selector);
let assets = [], selected = null, key = null, fingerprint = '', config;
async function api(path, data) {
  const response = await fetch(path, data ? {method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(data)} : {});
  const result = await response.json();
  if (!response.ok) throw new Error(result.message || 'Request failed. Refresh and try again.');
  return result;
}
function element(tag, text, className) {
  const node = document.createElement(tag); node.textContent = text;
  if (className) node.className = className;
  return node;
}
function button(text, action, secondary = false) {
  const node = element('button',text,secondary?'secondary':'');
  node.addEventListener('click', async () => {node.disabled=true;try {await action();} catch(e) {$('#message').textContent=e.message;} finally {node.disabled=false;}});
  return node;
}
function render() {
  $('#available').textContent = assets.filter(a=>!a.activeLoanId).length;
  $('#borrowed').textContent = assets.filter(a=>a.activeLoanId).length;
  $('#overdue').textContent = assets.filter(a=>a.overdue).length;
  $('#assets').replaceChildren();
  const mode = $('#filter').value;
  const shown = assets.filter(a=>mode==='all'||(mode==='available'?!a.activeLoanId:!!a.activeLoanId));
  for (const asset of shown) {
    const card = element('article','','card');
    card.append(element('span',asset.activeLoanId?(asset.overdue?'Overdue':'On loan'):'Available','badge'+(asset.activeLoanId?(asset.overdue?' late':' out'):'')),element('div',asset.category,'category'),element('h3',asset.name),element('p',asset.activeLoanId?`${asset.borrower} · Due ${asset.dueDate}`:'Available for your next project. Choose a return date within 14 days.'));
    const actions=element('div','','actions');
    actions.append(button('History',()=>history(asset),true));
    actions.append(asset.activeLoanId?button('Return equipment',async()=>{
      await api(`/api/assets/${asset.id}/loans/${asset.activeLoanId}/return`,{requestId:crypto.randomUUID()});
      await refresh('Equipment returned. Ready for the next borrower.'); await history(asset);
    }):button('Borrow',()=>{
      selected=asset;key=null;fingerprint='';$('#borrow-title').textContent=`Borrow ${asset.name}`;
      $('#borrow-form').reset();$('#due').min=config.today;$('#due').max=config.maxDueDate;$('#due').value=config.maxDueDate;$('#form-error').textContent='';$('#borrow-dialog').showModal();
    }));
    card.append(actions);$('#assets').append(card);
  }
  if (!shown.length) $('#assets').append(element('p','No equipment in this view.'));
}
async function refresh(message='Shelf updated.') {config=await api('/api/config');assets=await api('/api/assets');render();$('#message').textContent=message;}
async function history(asset) {
  const loans=await api(`/api/assets/${asset.id}/loans`);$('#history-title').textContent=`History · ${asset.name}`;$('#history').replaceChildren();
  $('.history > p').hidden=true;
  for (const loan of loans) $('#history').append(element('div',`${loan.borrower} · Due ${loan.dueDate} · ${loan.returnedAt?'Returned '+new Date(loan.returnedAt).toLocaleString():'On loan'} · ID ${loan.id}`,'event'));
  if (!loans.length) $('#history').append(element('p','No loans yet.'));
}
$('#filter').addEventListener('change',render);
$('#refresh').addEventListener('click',()=>refresh().catch(e=>$('#message').textContent=e.message));
$('#close-dialog').addEventListener('click',()=>$('#borrow-dialog').close());
$('#borrow-form').addEventListener('submit',async e=>{
  e.preventDefault();$('#submit').disabled=true;
  const data={borrower:$('#borrower').value.trim(),dueDate:$('#due').value};
  const next=JSON.stringify(data);if(next!==fingerprint){key=crypto.randomUUID();fingerprint=next;}
  try {await api(`/api/assets/${selected.id}/loans`,{...data,requestId:key});$('#borrow-dialog').close();await refresh('Loan confirmed. Enjoy creating.');await history(selected);}
  catch(error){$('#form-error').textContent=error.message;}finally{$('#submit').disabled=false;}
});
(async()=>{try{config=await api('/api/config');await refresh('Ready when you are. Use synthetic borrower names only.');}catch(e){$('#message').textContent=e.message;}})();
