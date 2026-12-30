(function(){
  var meds=[], clients=[], catalogItems=[], medicationClients={};
  function api(method,url,body){
    var headers={"Content-Type":"application/json"};
    if(method!=="GET"){
      var cookie=document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/);
      if(cookie) headers["X-XSRF-TOKEN"]=decodeURIComponent(cookie[1]);
    }
    return fetch(url,{method:method,headers:headers,credentials:"same-origin",body:body?JSON.stringify(body):undefined})
      .then(function(r){
        if(r.status===401){window.location.replace("/login.html");throw new Error("Sess\u00e3o encerrada");}
        return r.text().then(function(text){
          var data=null;
          try{data=text?JSON.parse(text):null;}catch(ignore){}
          if(!r.ok){
            var detail=data&&(data.detail||data.message||data.title||data.error);
            var error=new Error(detail||("Erro HTTP "+r.status));
            error.status=r.status;
            console.error("Falha na API",{method:method,url:url,status:r.status,detail:detail||null});
            throw error;
          }
          return r.status===204?null:data;
        });
      });
  }
  function reload(){
    return Promise.all([api("GET","/api/medications"),api("GET","/api/clients"),api("GET","/api/medication-catalog")])
      .then(function(r){
        meds=r[0]; clients=r[1]; catalogItems=r[2]; medicationClients={};
        clients.forEach(function(c){
          (c.medications||[]).forEach(function(m){ medicationClients[m.id]=c.id; });
        });
        render();
        if(!$("cliPanel").hidden) renderMedicationPicker();
      })
      .catch(function(){ toast("Não foi possível falar com o servidor"); });
  }
  var tab="home", filter="", levelFilter=null, editMed=null, editCatalogId=null, editCli=null, buyId=null, delId=null, delCli=null, delCatalogId=null;
  var currentUserRole="", currentUserId="", pharmacyUsers=[], editingPharmacyUserId=null;
  var selectedMedications=[];
  var $=function(id){return document.getElementById(id)};
  var billingData={plans:[],subscription:null,payments:[]};

  function esc(s){ return String(s).replace(/[&<>"']/g,function(c){return {"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]}); }
  function iso(d){ var m=d.getMonth()+1, x=d.getDate(); return d.getFullYear()+"-"+(m<10?"0":"")+m+"-"+(x<10?"0":"")+x; }
  function parse(s){ var p=s.split("-"); return new Date(+p[0],+p[1]-1,+p[2]); }
  function today(){ var t=new Date(); return new Date(t.getFullYear(),t.getMonth(),t.getDate()); }
  function addDays(d,n){ var r=new Date(d); r.setDate(r.getDate()+n); return r; }
  function fmt(d){ return d.toLocaleDateString("pt-BR",{day:"2-digit",month:"short"}).replace(".",""); }
  function money(v){ return v.toLocaleString("pt-BR",{style:"currency",currency:"BRL"}); }
  function num(v){ return (Math.round(v*100)/100).toLocaleString("pt-BR"); }
  function client(id){ return clients.filter(function(c){return c.id===id})[0]; }
  function clientForMedication(m){ return client(medicationClients[m.id]); }

  function calc(m){
    var elapsed=Math.round((today()-parse(m.stockDate))/86400000);
    var remaining=Math.max(0,m.stock-m.perDay*elapsed);
    var daysLeft=Math.floor(remaining/m.perDay);
    var runOut=addDays(today(),daysLeft);
    var level= daysLeft<=m.alertDays ? "red" : (daysLeft<=m.alertDays*2 ? "soon" : "ok");
    var startingDays=m.stock/m.perDay;
    var daysUntilPurchaseDeadline=startingDays-m.alertDays;
    var elapsedTowardDeadline=startingDays-daysLeft;
    var pct=daysUntilPurchaseDeadline<=0?100:Math.max(0,Math.min(100,Math.round(elapsedTowardDeadline/daysUntilPurchaseDeadline*100)));
    return {remaining:remaining,daysLeft:daysLeft,runOut:runOut,buyBy:addDays(runOut,-m.alertDays),level:level,
            pct:pct};
  }
  function label(c){ return c.daysLeft===0?"Acabou":c.level==="red"?"Comprar agora":c.level==="soon"?"Comprar em breve":"Estoque em dia"; }
  function wa(cl,m,c){
    var d=cl.phone.replace(/\D/g,""); if(!d) return "";
    if(d.length<=11) d="55"+d;
    var txt="Olá, "+cl.name.split(" ")[0]+"! Aqui é da Drogarias RedeNova. Seu "+m.name+(m.dose?" "+m.dose:"")+" deve acabar em "+fmt(c.runOut)+". Quer que a gente separe uma caixa para você?";
    return "https://wa.me/"+d+"?text="+encodeURIComponent(txt);
  }
  function toast(t){ var e=$("toast"); e.textContent=t; e.hidden=false; clearTimeout(toast.h); toast.h=setTimeout(function(){e.hidden=true},2600); }

  function renderMeds(){
    var f=$("filter"), opts='<option value="">Todos os clientes</option>';
    clients.slice().sort(function(a,b){return a.name.localeCompare(b.name)}).forEach(function(c){ opts+='<option value="'+c.id+'">'+esc(c.name)+'</option>'; });
    f.innerHTML=opts; f.value=filter;
    var items=meds.filter(function(m){return medicationClients[m.id]&&(!filter||medicationClients[m.id]===filter)})
      .map(function(m){return {m:m,c:calc(m)}})
      .filter(function(i){return !levelFilter||i.c.level===levelFilter})
      .sort(function(a,b){return a.c.daysLeft-b.c.daysLeft});
    if(!items.length){
      var emptyMessage=levelFilter
        ?'<h2>Nenhum cliente nesta situação</h2><p>Não há medicamentos vinculados com o status selecionado.</p>'
        :'<h2>Nenhum medicamento vinculado</h2><p>Cadastre um cliente e selecione medicamentos do catálogo para acompanhar o estoque.</p>';
      $("medList").innerHTML='<div class="empty">'+emptyMessage+'</div>';
      return;
    }
    $("medList").innerHTML=items.map(function(i){
      var m=i.m,c=i.c,cl=clientForMedication(m);
      var h='<article class="card '+c.level+'" data-id="'+m.id+'">'+
        '<div class="top"><div><h2>'+esc(m.name)+'</h2><div class="dose">'+(m.dose?esc(m.dose)+' · ':'')+num(m.perDay)+' por dia · caixa com '+m.boxQty+'</div>'+
        '<div class="who">'+(cl?esc(cl.name):'Sem cliente vinculado')+'</div></div><span class="chip">'+label(c)+'</span></div>'+
        '<div class="facts"><span>Restam <b>'+num(c.remaining)+'</b> ('+c.daysLeft+' '+(c.daysLeft===1?'dia':'dias')+')</span>'+
        '<span>Acaba em <b>'+fmt(c.runOut)+'</b></span>'+
        '<span>'+(c.level==="red"?'Prazo de compra <b>vencido</b>':'Comprar até <b>'+fmt(c.buyBy)+'</b>')+'</span>'+
        (m.price?'<span>Caixa <b>'+money(m.price)+'</b></span>':'')+'</div>'+
        '<div class="track" role="img" aria-label="'+c.daysLeft+' dias de estoque"><div class="fill" style="width:'+c.pct+'%"></div></div>';
      if(buyId===m.id){
        h+='<div class="buy"><label>Caixas compradas<input type="number" id="buyQty" min="1" step="1" value="1"></label>'+
           '<button class="p" data-act="buyOk">Confirmar compra</button><button data-act="buyNo">Cancelar</button></div>';
      } else {
        var link=cl&&c.level!=="ok"?wa(cl,m,c):"";
        h+='<div class="acts"><button class="p" data-act="buy">Registrar recompra</button>'+
           (link?'<a class="btn wa" href="'+link+'" target="_blank" rel="noopener">Avisar no WhatsApp</a>':'')+
           '<button data-act="edit">Editar</button><button class="d" data-act="del">'+(delId===m.id?'Confirmar exclusão':'Excluir')+'</button></div>';
      }
      return h+'</article>';
    }).join("");
  }

  function renderHome(){
    var tracked=meds.filter(function(m){return !!medicationClients[m.id]});
    var n={red:0,soon:0,ok:0};
    tracked.forEach(function(m){n[calc(m).level]++});
    $("summary").innerHTML=
      '<button type="button" class="sum all" data-level-filter="all" aria-pressed="'+(!levelFilter)+'"><b>'+tracked.length+'</b><span>todos os medicamentos</span></button>'+
      '<button type="button" class="sum r" data-level-filter="red" aria-pressed="'+(levelFilter==="red")+'"><b>'+n.red+'</b><span>comprar agora</span></button>'+
      '<button type="button" class="sum s" data-level-filter="soon" aria-pressed="'+(levelFilter==="soon")+'"><b>'+n.soon+'</b><span>comprar em breve</span></button>'+
      '<button type="button" class="sum o" data-level-filter="ok" aria-pressed="'+(levelFilter==="ok")+'"><b>'+n.ok+'</b><span>estoque em dia</span></button>';
  }

  function renderCatalog(){
    if(!catalogItems.length){
      $("catalogList").innerHTML='<div class="empty"><h2>Catálogo vazio</h2><p>Cadastre os medicamentos da loja para reutilizá-los nos clientes.</p></div>';
      return;
    }
    $("catalogList").innerHTML=catalogItems.map(function(m){
      return '<article class="card cli" data-id="'+m.id+'"><div class="top"><div><h2>'+esc(m.name)+'</h2>'+
        '<div class="dose">'+(m.dose?esc(m.dose)+' · ':'')+'caixa com '+m.boxQty+'</div></div>'+
        (m.price?'<span class="chip">'+money(m.price)+'</span>':'')+'</div>'+
        '<div class="acts"><button data-act="catalogEdit">Editar</button>'+
        '<button class="d" data-act="catalogDel">'+(delCatalogId===m.id?'Confirmar exclusão':'Excluir')+'</button></div></article>';
    }).join("");
  }

  function renderClients(){
    if(!clients.length){
      $("cliList").innerHTML='<div class="empty"><h2>Nenhum cliente cadastrado</h2><p>Cadastre o primeiro cliente para vincular os medicamentos de uso contínuo dele.</p></div>';
      return;
    }
    $("cliList").innerHTML=clients.slice().sort(function(a,b){return a.name.localeCompare(b.name)}).map(function(cl){
      var mine=cl.medications||[];
      var urgent=mine.filter(function(m){return calc(m).level==="red"}).length;
      var h='<article class="card cli" data-id="'+cl.id+'"><div class="top"><div><h2>'+esc(cl.name)+'</h2>'+
        '<div class="dose">'+(cl.phone?esc(cl.phone):'Sem telefone')+(cl.cpf?' · CPF '+esc(cl.cpf):'')+'</div></div>'+
        (urgent?'<span class="chip" style="background:var(--red-bg);color:var(--red)">'+urgent+' para comprar</span>':'')+'</div>'+
        '<div class="facts"><span><b>'+mine.length+'</b> '+(mine.length===1?'medicamento':'medicamentos')+' vinculado'+(mine.length===1?'':'s')+'</span>'+
        (cl.notes?'<span>'+esc(cl.notes)+'</span>':'')+'</div>'+
        '<div class="acts"><button class="p" data-act="cliMeds">Ver medicamentos</button><button data-act="cliAdd">Vincular medicamento</button>'+
        '<button data-act="cliEdit">Editar</button><button class="d" data-act="cliDel">'+(delCli===cl.id?'Confirmar exclusão'+(mine.length?' (desvincula '+mine.length+')':''):'Excluir')+'</button></div></article>';
      return h;
    }).join("");
  }

  function render(){
    var tabs=$("tabHome").parentElement;
    var visibleTabCount=tabs.querySelectorAll("button[data-tab]:not([hidden])").length;
    tabs.style.setProperty("--tab-count",visibleTabCount);
    $("tabHome").setAttribute("aria-selected",tab==="home");
    $("tabMeds").setAttribute("aria-selected",tab==="meds");
    $("tabClients").setAttribute("aria-selected",tab==="clients");
    $("tabBilling").setAttribute("aria-selected",tab==="billing");
    $("tabUsers").setAttribute("aria-selected",tab==="users");
    $("viewHome").hidden=tab!=="home";
    $("viewMeds").hidden=tab!=="meds";
    $("viewClients").hidden=tab!=="clients";
    $("viewBilling").hidden=tab!=="billing";
    $("viewUsers").hidden=tab!=="users";
    renderHome(); renderMeds(); renderCatalog(); renderClients();
    if(tab==="billing") loadBilling();
  }

  function pharmacyRoleLabel(role){
    return role==="PHARMACY_ADMIN"?"Administrador da farm\u00e1cia":"Usu\u00e1rio da farm\u00e1cia";
  }
  function renderPharmacyUsers(){
    $("pharmacyUserList").innerHTML=pharmacyUsers.length?pharmacyUsers.map(function(user){
      var deleteButton=user.id===currentUserId?"":'<button type="button" class="danger-button" data-delete-pharmacy-user="'+esc(user.id)+'">Excluir</button>';
      return '<div class="admin-list-row"><b>'+esc(user.name)+'</b><span>'+esc(user.email)+'</span><small>'+pharmacyRoleLabel(user.role)+' &middot; '+(user.enabled?"Ativo":"Desativado")+'</small><div class="admin-row-actions"><button type="button" data-edit-pharmacy-user="'+esc(user.id)+'">Editar</button>'+deleteButton+'</div></div>';
    }).join(""):'<p class="muted">Nenhum usu\u00e1rio cadastrado nesta farm\u00e1cia.</p>';
  }
  function loadPharmacyUsers(){
    api("GET","/api/pharmacy/users").then(function(users){pharmacyUsers=users||[];renderPharmacyUsers();})
      .catch(function(){pharmacyUserNotice("N\u00e3o foi poss\u00edvel carregar os usu\u00e1rios desta farm\u00e1cia.",true);});
  }
  function pharmacyUserNotice(text,error){
    var el=$("pharmacyUserMessage");el.textContent=text;el.className="admin-alert"+(error?" error":"");el.hidden=false;
  }
  function cancelPharmacyUserEdit(){
    editingPharmacyUserId=null;
    $("pharmacyUserForm").reset();
    $("pharmacyUserPasswordFields").hidden=false;
    $("pharmacyUserPassword").required=true;
    $("pharmacyUserRole").disabled=false;
    $("pharmacyUserEnabledFields").hidden=true;
    $("pharmacyUserEnabled").disabled=false;
    $("pharmacyUserFormTitle").textContent="Cadastrar usu\u00e1rio";
    $("pharmacyUserFormEyebrow").textContent="NOVO ACESSO";
    $("pharmacyUserSubmit").textContent="Criar usu\u00e1rio";
    $("pharmacyUserCancelEdit").hidden=true;
  }
  $("pharmacyUserList").addEventListener("click",function(event){
    var deleteButton=event.target.closest("button[data-delete-pharmacy-user]");
    if(deleteButton){
      var userToDelete=pharmacyUsers.filter(function(item){return item.id===deleteButton.getAttribute("data-delete-pharmacy-user");})[0];
      if(!userToDelete||!window.confirm("Deseja excluir permanentemente o usuário "+userToDelete.name+"?"))return;
      api("DELETE","/api/pharmacy/users/"+userToDelete.id).then(function(){
        if(editingPharmacyUserId===userToDelete.id)cancelPharmacyUserEdit();
        pharmacyUserNotice("Usuário excluído.");
        return loadPharmacyUsers();
      }).catch(function(error){pharmacyUserNotice("Não foi possível excluir o usuário: "+error.message,true);});
      return;
    }
    var button=event.target.closest("button[data-edit-pharmacy-user]");
    if(!button)return;
    var user=pharmacyUsers.filter(function(item){return item.id===button.getAttribute("data-edit-pharmacy-user");})[0];
    if(!user)return;
    editingPharmacyUserId=user.id;
    $("pharmacyUserName").value=user.name;
    $("pharmacyUserEmail").value=user.email;
    $("pharmacyUserRole").value=user.role;
    $("pharmacyUserEnabled").value=String(user.enabled);
    $("pharmacyUserPasswordFields").hidden=true;
    $("pharmacyUserPassword").required=false;
    $("pharmacyUserRole").disabled=user.id===currentUserId;
    $("pharmacyUserEnabled").disabled=user.id===currentUserId;
    $("pharmacyUserEnabledFields").hidden=false;
    $("pharmacyUserFormTitle").textContent="Editar usu\u00e1rio";
    $("pharmacyUserFormEyebrow").textContent="EDI\u00c7\u00c3O DO ACESSO";
    $("pharmacyUserSubmit").textContent="Salvar altera\u00e7\u00f5es";
    $("pharmacyUserCancelEdit").hidden=false;
    $("pharmacyUserForm").scrollIntoView({behavior:"smooth",block:"start"});
    $("pharmacyUserName").focus();
  });
  $("pharmacyUserCancelEdit").addEventListener("click",cancelPharmacyUserEdit);

  function loadBilling(){
    function loadData(){
      Promise.all([api("GET","/api/billing/plans"),api("GET","/api/billing/subscription"),api("GET","/api/billing/payments")])
        .then(function(values){billingData={plans:values[0]||[],subscription:values[1],payments:values[2]||[]};renderBilling();})
        .catch(function(){billingNotice("N\u00e3o foi poss\u00edvel carregar os dados da assinatura.",true);});
    }
    var params=new URLSearchParams(window.location.search);
    var paymentId=params.get("payment_id")||params.get("collection_id");
    if(params.get("billing")==="return"&&paymentId){
      api("POST","/api/billing/confirm-payment?paymentId="+encodeURIComponent(paymentId),{})
        .then(function(){params.delete("payment_id");params.delete("collection_id");params.delete("billing");
          var query=params.toString();window.history.replaceState({},"",window.location.pathname+(query?"?"+query:"")+window.location.hash);loadData();})
        .catch(function(error){billingNotice("O Mercado Pago retornou o pagamento, mas n\u00e3o foi poss\u00edvel vincul\u00e1-lo \u00e0 assinatura: "+error.message,true);loadData();});
    }else loadData();
  }
  function billingNotice(text,error){var el=$("billingMessage");el.textContent=text;el.className="admin-alert"+(error?" error":"");el.hidden=false;}
  function renderBilling(){
    var s=billingData.subscription;
    if(s&&s.status==="NONE")s=null;
    var statusClass=s?" billing-status-"+String(s.status||"").toLowerCase():"";
    var statusLabels={ACTIVE:"Ativa",PENDING:"Aguardando pagamento",TRIAL:"Período de teste",OVERDUE:"Pagamento atrasado",SUSPENDED:"Suspensa",CANCELED:"Cancelada"};
    $("currentSubscription").innerHTML=s
      ?'<div class="billing-current-content"><div><p class="eyebrow">ASSINATURA ATUAL</p><div class="billing-current-title"><h2>'+esc(s.planName)+'</h2><span class="billing-status'+statusClass+'">'+esc(statusLabels[s.status]||s.status)+'</span></div><p class="billing-current-detail">'+esc(s.billingPeriod==="ANNUAL"?"Plano anual":"Plano mensal")+' <span>&middot;</span> '+money(Number(s.amount))+'</p>'+
        (s.trialEndsAt?'<p class="billing-current-detail">Teste at\u00e9 '+new Date(s.trialEndsAt).toLocaleDateString("pt-BR")+'</p>':'')+
        (s.nextPaymentAt?'<p class="billing-current-detail">Pr\u00f3xima cobran\u00e7a em '+new Date(s.nextPaymentAt).toLocaleDateString("pt-BR")+'</p>':'')+'</div><div class="billing-current-actions">'+
        (s.checkoutUrl&&s.status==="PENDING"?'<a class="btn p" href="'+esc(s.checkoutUrl)+'">Continuar pagamento</a>':'')+
        (s.status!=="CANCELED"?'<button type="button" class="billing-cancel-button" id="cancelSubscription">Cancelar assinatura</button>':'')+'</div></div>'
      :'<div class="billing-empty-current"><span class="billing-empty-icon" aria-hidden="true">&#10003;</span><div><p class="eyebrow">PRONTO PARA CRESCER?</p><h2>Escolha seu plano</h2><p>Selecione a op\u00e7\u00e3o que combina com o momento da sua farm\u00e1cia.</p></div></div>';
    $("billingPlans").innerHTML=billingData.plans.length?billingData.plans.map(function(p){
      var hasCurrent=s&&["PENDING","TRIAL","ACTIVE","OVERDUE","SUSPENDED"].indexOf(s.status)>=0;
      var annualAmount=Number(p.annualPrice),monthlyAmount=Number(p.monthlyPrice);
      var savingPercent=p.annualPrice!=null&&monthlyAmount>0&&annualAmount<monthlyAmount*12?Math.round((1-annualAmount/(monthlyAmount*12))*100):0;
      var badges=(p.trialDays?'<span class="billing-plan-badge">'+p.trialDays+' dias gr\u00e1tis</span>':'')+
        (savingPercent?'<span class="billing-plan-badge billing-saving-badge">Economize '+savingPercent+'% no anual</span>':'');
      var annualPrice=p.annualPrice!=null?'<div class="billing-annual-price"><span>Plano anual</span><b>'+money(annualAmount)+'<small>/ano</small></b></div>':'';
      var features=(p.features||[]).map(function(f){return '<li>'+esc(f)+'</li>';}).join("");
      var actions=hasCurrent?'<button type="button" class="billing-plan-locked" disabled>J\u00e1 existe uma assinatura</button>':
        '<label class="billing-email">E-mail para cobran\u00e7a<input type="email" data-payer-email="'+esc(p.id)+'" placeholder="voce@exemplo.com" required></label><div class="billing-plan-actions"><button type="button" class="p" data-checkout="'+esc(p.id)+'" data-period="MONTHLY">Assinar mensal</button>'+
        (p.annualPrice!=null?'<button type="button" class="billing-annual-button" data-checkout="'+esc(p.id)+'" data-period="ANNUAL">Assinar anual</button>':'')+'</div>';
      return '<article class="billing-plan-card"><div class="billing-plan-badges"><span class="billing-plan-category">'+esc(p.category||"PLANO")+'</span>'+badges+'</div><h3>'+esc(p.name)+'</h3><p class="billing-plan-description">'+esc(p.description||"")+'</p><div class="billing-monthly-price"><b>'+money(monthlyAmount)+'</b><span>/m\u00eas</span></div>'+annualPrice+'<ul class="billing-features">'+features+'</ul>'+actions+'</article>';
    }).join(""):'<div class="empty"><p>Nenhum plano dispon\u00edvel.</p></div>';
    $("billingPayments").innerHTML=billingData.payments.length?billingData.payments.map(function(p){return '<div class="admin-list-row"><b>'+money(Number(p.amount))+' &middot; '+esc(p.status)+'</b><span>'+esc(p.providerStatus||"")+(p.approvedAt?' &middot; '+new Date(p.approvedAt).toLocaleDateString("pt-BR"):"")+'</span></div>';}).join(""):'<p class="muted">Nenhum pagamento dispon\u00edvel.</p>';
  }
  function showPanel(id){
    var panel=$(id);
    document.querySelectorAll(".panel").forEach(function(item){item.classList.remove("is-active");});
    panel.hidden=false; panel.classList.add("is-active"); document.body.classList.add("form-open");
  }
  function closePanel(panel){
    if(panel){panel.hidden=true; panel.classList.remove("is-active");}
    if(!document.querySelector(".panel.is-active")) document.body.classList.remove("form-open");
  }
  function openMed(m){
    editMed=m?m.id:null;
    $("medTitle").textContent=m?"Editar medicamento":"Novo medicamento";
    var f=$("medForm"); f.reset();
    if(m){
      f.name.value=m.name; f.dose.value=m.dose||""; f.perDay.value=m.perDay; f.boxQty.value=m.boxQty;
      f.stock.value=Math.floor(calc(m).remaining); f.alertDays.value=m.alertDays; f.price.value=m.price||"";
    }
    showPanel("medPanel"); f.name.focus();
  }
  function openCli(c){
    editCli=c?c.id:null;
    selectedMedications=[];
    $("cliTitle").textContent=c?"Editar cliente":"Novo cliente";
    var f=$("cliForm"); f.reset();
    if(c){ f.name.value=c.name; f.phone.value=c.phone||""; f.cpf.value=c.cpf||""; f.notes.value=c.notes||""; }
    renderMedicationPicker();
    showPanel("cliPanel"); f.name.focus();
  }
  function renderMedicationPicker(){
    var select=$("medicationToAdd"), selected=$("selectedMedications");
    var query=$("medicationSearch").value.trim().toLocaleLowerCase("pt-BR");
    var currentClient=editCli?client(editCli):null;
    var currentCatalogIds=currentClient?(currentClient.medications||[]).map(function(m){return m.catalogItemId}):[];
    var unassigned=catalogItems.filter(function(m){
      return currentCatalogIds.indexOf(m.id)<0&&
        !selectedMedications.some(function(selectedMedication){return selectedMedication.catalogId===m.id});
    });
    var available=unassigned.filter(function(m){return (m.name+" "+(m.dose||"")).toLocaleLowerCase("pt-BR").indexOf(query)>=0})
      .sort(function(a,b){return a.name.localeCompare(b.name)});
    var emptyLabel=available.length?'Selecione um medicamento':(unassigned.length?'Nenhum medicamento encontrado':'Nenhum medicamento disponível');
    select.innerHTML='<option value="">'+emptyLabel+'</option>'+
      available.map(function(m){return '<option value="'+m.id+'">'+esc(m.name)+(m.dose?' · '+esc(m.dose):'')+'</option>'}).join("");
    selected.innerHTML=selectedMedications.map(function(assignment,index){
      var m=catalogItems.filter(function(x){return x.id===assignment.catalogId})[0];
      if(!m) return "";
      return '<div class="selected-med-item"><b>'+esc(m.name)+(m.dose?' · '+esc(m.dose):'')+'</b>'+
        '<label>Doses por dia<input type="number" min="0.25" step="0.25" name="perDay" data-assignment-index="'+index+'" value="'+assignment.perDay+'" required></label>'+
        '<label>Estoque do cliente<input type="number" min="0" step="1" name="stock" data-assignment-index="'+index+'" value="'+assignment.stock+'" required></label>'+
        '<label>Avisar com quantos dias<input type="number" min="1" step="1" name="alertDays" data-assignment-index="'+index+'" value="'+assignment.alertDays+'" required></label>'+
        '<button type="button" data-remove-assignment="'+index+'">Remover</button></div>';
    }).join("");
  }
  function openCatalog(item){
    editCatalogId=item?item.id:null;
    $("catalogTitle").textContent=item?"Editar medicamento do catálogo":"Novo medicamento no catálogo";
    var f=$("catalogForm"); f.reset();
    if(item){ f.name.value=item.name; f.dose.value=item.dose||""; f.boxQty.value=item.boxQty; f.price.value=item.price||""; }
    showPanel("catalogPanel"); f.name.focus();
  }
  function setTab(t){ closePanel(document.querySelector(".panel.is-active")); tab=t; delId=null; delCli=null; buyId=null; render(); }
  document.addEventListener("keydown",function(e){if(e.key==="Escape") closePanel(document.querySelector(".panel.is-active"));});

  document.querySelectorAll("[data-tab]").forEach(function(b){ b.onclick=function(){ setTab(b.getAttribute("data-tab")); }; });
  $("refreshBilling").addEventListener("click",loadBilling);
  $("billingPlans").addEventListener("click",function(event){
    var button=event.target.closest("button[data-checkout]");if(!button)return;
    var planId=button.getAttribute("data-checkout"), email=$("billingPlans").querySelector("[data-payer-email='"+planId+"']");
    if(!email||!email.reportValidity())return;
    api("POST","/api/billing/subscription",{planId:planId,billingPeriod:button.getAttribute("data-period"),payerEmail:email.value.trim()})
      .then(function(result){window.location.assign(result.checkoutUrl);})
      .catch(function(error){billingNotice("Falha ao iniciar o checkout: "+error.message,true);});
  });
  $("currentSubscription").addEventListener("click",function(event){
    if(event.target.id!=="cancelSubscription")return;
    if(!window.confirm("Deseja cancelar a assinatura?"))return;
    api("POST","/api/billing/subscription/cancel",{}).then(function(){billingNotice("Solicitação de cancelamento concluída.");loadBilling();})
      .catch(function(error){billingNotice("Não foi possível cancelar: "+error.message,true);});
  });
  document.querySelectorAll("[data-close]").forEach(function(b){ b.onclick=function(){
    var target=b.getAttribute("data-close");
    closePanel($(target==="med"?"medPanel":target==="catalog"?"catalogPanel":"cliPanel"));
  }; });
  $("btnNewMed").onclick=function(){ openCatalog(null); };
  $("btnNewCli").onclick=function(){ openCli(null); };
  $("addMedication").onclick=function(){
    var id=$("medicationToAdd").value;
    if(!id) return;
    selectedMedications.push({catalogId:id,perDay:1,stock:"",alertDays:7});
    $("medicationSearch").value="";
    renderMedicationPicker();
  };
  $("medicationSearch").oninput=renderMedicationPicker;
  $("selectedMedications").onclick=function(e){
    var b=e.target.closest("[data-remove-assignment]"); if(!b) return;
    selectedMedications.splice(+b.getAttribute("data-remove-assignment"),1);
    renderMedicationPicker();
  };
  $("selectedMedications").oninput=function(e){
    var index=+e.target.getAttribute("data-assignment-index");
    var field=e.target.name;
    if(selectedMedications[index]&&field) selectedMedications[index][field]=+e.target.value;
  };
  $("filter").onchange=function(e){ filter=e.target.value; levelFilter=null; renderHome(); renderMeds(); };
  $("summary").onclick=function(e){
    var button=e.target.closest("[data-level-filter]");
    if(!button) return;
    var selected=button.getAttribute("data-level-filter");
    levelFilter=selected==="all"?null:(levelFilter===selected?null:selected);
    filter="";
    renderHome();
    renderMeds();
  };

  function fail(){ toast("Não foi possível salvar. Tente de novo."); }
  $("catalogForm").onsubmit=function(e){
    e.preventDefault(); var f=e.target, was=editCatalogId;
    var d={name:f.name.value.trim(),dose:f.dose.value.trim(),boxQty:+f.boxQty.value,price:f.price.value?+f.price.value:0};
    if(!d.name) return;
    (was?api("PUT","/api/medication-catalog/"+was,d):api("POST","/api/medication-catalog",d)).then(function(){
      closePanel($("catalogPanel")); toast(was?"Medicamento do catálogo atualizado":"Medicamento cadastrado no catálogo"); return reload();
    }).catch(fail);
  };
  $("medForm").onsubmit=function(e){
    e.preventDefault(); var f=e.target, was=editMed;
    var d={name:f.name.value.trim(),dose:f.dose.value.trim(),perDay:+f.perDay.value,boxQty:+f.boxQty.value,
           stock:+f.stock.value,stockDate:iso(today()),alertDays:+f.alertDays.value,price:f.price.value?+f.price.value:0};
    if(!d.name) return;
    (was?api("PUT","/api/medications/"+was,d):api("POST","/api/medications",d)).then(function(){
      closePanel($("medPanel")); toast(was?"Medicamento atualizado":"Medicamento cadastrado"); return reload();
    }).catch(fail);
  };
  $("cliForm").onsubmit=function(e){
    e.preventDefault(); var f=e.target, was=editCli;
    var d={name:f.name.value.trim(),phone:f.phone.value.trim(),cpf:f.cpf.value.trim(),notes:f.notes.value.trim(),
           medications:selectedMedications.map(function(m){return {catalogId:m.catalogId,perDay:+m.perDay,stock:+m.stock,alertDays:+m.alertDays}})};
    if(!d.name) return;
    (was?api("PUT","/api/clients/"+was,d):api("POST","/api/clients",d)).then(function(){
      closePanel($("cliPanel")); toast(was?"Cliente atualizado":"Cliente cadastrado"); return reload();
    }).catch(fail);
  };

  $("catalogList").onclick=function(e){
    var b=e.target.closest("button"); if(!b) return;
    var id=b.closest(".card").getAttribute("data-id"), act=b.getAttribute("data-act");
    var item=catalogItems.filter(function(m){return m.id===id})[0];
    if(act==="catalogEdit") openCatalog(item);
    else if(act==="catalogDel"){
      if(delCatalogId===id){
        api("DELETE","/api/medication-catalog/"+id).then(function(){
          delCatalogId=null; toast("Medicamento removido do catálogo"); return reload();
        }).catch(fail);
      } else { delCatalogId=id; renderCatalog(); }
    }
  };

  $("medList").onclick=function(e){
    var b=e.target.closest("button"); if(!b) return;
    var id=b.closest(".card").getAttribute("data-id"), act=b.getAttribute("data-act");
    var m=meds.filter(function(x){return x.id===id})[0];
    if(act!=="del") delId=null;
    if(act==="buy"){ buyId=id; render(); var q=$("buyQty"); if(q) q.focus(); }
    else if(act==="buyNo"){ buyId=null; render(); }
    else if(act==="buyOk"){
      var qty=Math.max(1,parseInt($("buyQty").value,10)||1);
      var body=Object.assign({},m,{stock:calc(m).remaining+qty*m.boxQty,stockDate:iso(today())});
      api("PUT","/api/medications/"+id,body).then(function(){
        buyId=null; toast("Recompra registrada: +"+qty*m.boxQty+" unidades"); return reload();
      }).catch(fail);
    }
    else if(act==="edit"){ openMed(m); window.scrollTo({top:0,behavior:"smooth"}); }
    else if(act==="del"){
      if(delId===id){
        api("DELETE","/api/medications/"+id).then(function(){ delId=null; toast("Medicamento excluído"); return reload(); }).catch(fail);
      } else { delId=id; render(); }
    }
  };
  $("cliList").onclick=function(e){
    var b=e.target.closest("button"); if(!b) return;
    var id=b.closest(".card").getAttribute("data-id"), act=b.getAttribute("data-act");
    var cl=client(id);
    if(act!=="cliDel") delCli=null;
    if(act==="cliMeds"){ filter=id; levelFilter=null; setTab("home"); }
    else if(act==="cliAdd"){ openCli(cl); window.scrollTo({top:0,behavior:"smooth"}); }
    else if(act==="cliEdit"){ openCli(cl); window.scrollTo({top:0,behavior:"smooth"}); }
    else if(act==="cliDel"){
      if(delCli===id){
        api("DELETE","/api/clients/"+id).then(function(){ delCli=null; if(filter===id) filter=""; toast("Cliente excluído"); return reload(); }).catch(fail);
      } else { delCli=id; renderClients(); }
    }
  };

  $("btnList").onclick=function(){
    var need=meds.filter(function(m){return medicationClients[m.id]&&(!filter||medicationClients[m.id]===filter)&&calc(m).level==="red"});
    if(!need.length){ toast("Nenhum medicamento precisa de compra agora"); return; }
    var total=0;
    var lines=need.map(function(m){ if(m.price) total+=m.price; var cl=clientForMedication(m);
      return "- "+(cl?cl.name+": ":"")+m.name+(m.dose?" "+m.dose:"")+" (1 caixa com "+m.boxQty+")"; });
    var txt="Lista de compras - Drogarias RedeNova\n"+lines.join("\n")+(total?"\nTotal estimado: "+money(total):"");
    try{ navigator.clipboard.writeText(txt).then(function(){toast("Lista copiada")},function(){toast("Não foi possível copiar a lista")}); }
    catch(err){ toast("Não foi possível copiar a lista"); }
  };

  $("pharmacyUserForm").addEventListener("submit",function(event){
    event.preventDefault();
    if(currentUserRole!=="PHARMACY_ADMIN") return;
    var request={
      name:$("pharmacyUserName").value.trim(),
      email:$("pharmacyUserEmail").value.trim(),
      role:$("pharmacyUserRole").value
    };
    var method="POST",url="/api/pharmacy/users";
    if(editingPharmacyUserId){
      method="PUT";url+="/"+editingPharmacyUserId;
      request.enabled=$("pharmacyUserEnabled").value==="true";
    }else{
      request.password=$("pharmacyUserPassword").value;
    }
    api(method,url,request).then(function(){
      var wasEditing=!!editingPharmacyUserId;
      cancelPharmacyUserEdit();
      pharmacyUserNotice(wasEditing?"Usu\u00e1rio atualizado.":"Usu\u00e1rio cadastrado e vinculado \u00e0 sua farm\u00e1cia.");
      return loadPharmacyUsers();
    }).catch(function(error){pharmacyUserNotice("N\u00e3o foi poss\u00edvel salvar o usu\u00e1rio: "+error.message,true);});
  });

  var logoutButton=document.getElementById("logoutButton");
  if(logoutButton) logoutButton.onclick=function(){
    var cookie=document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/);
    fetch("/logout",{method:"POST",credentials:"same-origin",headers:cookie?{"X-XSRF-TOKEN":decodeURIComponent(cookie[1])}:{}})
      .then(function(){window.location.replace("/login.html?logout");});
  };  fetch("/api/auth/csrf",{credentials:"same-origin"}).then(function(r){if(!r.ok)throw new Error("Falha de autenticação");return r.json();})
    .then(function(){return api("GET","/api/auth/me");})
    .then(function(user){
      currentUserRole=user.role;
      currentUserId=user.id;
      document.getElementById("loggedUserName").textContent=user.name;
      document.getElementById("tabBilling").hidden=user.role==="PHARMACY_USER";
      $("tabUsers").hidden=currentUserRole!=="PHARMACY_ADMIN";
      render();
      if(currentUserRole==="PHARMACY_ADMIN") loadPharmacyUsers();
      return reload();
    })
    .catch(function(){window.location.replace("/login.html");});
})();
