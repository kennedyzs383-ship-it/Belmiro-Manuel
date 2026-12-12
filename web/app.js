(() => {
  const $ = (id) => document.getElementById(id);
  const STORAGE_KEY = "siteforge.web.projects.v1";
  const ENDPOINT_KEY = "siteforge.web.endpoint.v1";
  let projects = loadProjects();
  let previewUrls = [];
  let currentPreviewUrl = "";
  let previewCount = Number(sessionStorage.getItem("siteforge.preview.count") || 0);

  function loadProjects(){try{return JSON.parse(localStorage.getItem(STORAGE_KEY)||"[]")}catch{return []}}
  function saveProjects(){localStorage.setItem(STORAGE_KEY,JSON.stringify(projects))}
  function toast(message){const el=$("toast");el.textContent=message;el.classList.add("show");clearTimeout(toast.timer);toast.timer=setTimeout(()=>el.classList.remove("show"),2800)}
  function escapeHtml(s){return String(s).replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]))}
  function navigate(page){document.querySelectorAll(".page").forEach(p=>p.classList.toggle("active",p.id==="page-"+page));document.querySelectorAll(".nav-link[data-page]").forEach(b=>b.classList.toggle("active",b.dataset.page===page));const labels={overview:"Visão geral",websites:"Os meus websites",upload:"Carregar projeto",deployments:"Publicações",domains:"Domínios",settings:"Definições"};$("crumb").textContent=labels[page]||page;$("sidebar").classList.remove("open");if(page==="overview"||page==="websites")renderProjects();if(page==="overview")updateStats();window.scrollTo(0,0)}
  document.addEventListener("click",e=>{const b=e.target.closest("[data-page]");if(b){e.preventDefault();navigate(b.dataset.page)}});
  $("mobileMenu").addEventListener("click",()=>$("sidebar").classList.toggle("open"));
  function updateStats(){$("statProjects").textContent=projects.length;$("statPreviews").textContent=previewCount}
  function renderProjects(){
    const html=projects.length?projects.map(p=>`<article class="project-row"><div class="project-main"><div class="project-icon">▣</div><div><strong>${escapeHtml(p.name)}</strong><small>${escapeHtml(p.source)} · ${p.files} ficheiro(s) · ${new Date(p.createdAt).toLocaleDateString("pt-PT")}</small></div></div><div class="project-actions"><button class="outline small" data-preview-project="${p.id}">Pré-visualizar</button><button class="outline small" data-remove-project="${p.id}">Remover</button></div></article>`).join(""):"<div class='empty-state'><div class='empty-icon'>▱</div><strong>Ainda não tens projetos</strong><p>Carrega o teu primeiro website para começar.</p><button class='outline' data-page='upload'>Carregar projeto</button></div>";
    $("recentProjects").className=projects.length?"project-list":"project-list empty-state";$("allProjects").className=projects.length?"project-list":"project-list empty-state";$("recentProjects").innerHTML=html;$("allProjects").innerHTML=html;updateStats();
  }
  document.addEventListener("click",e=>{
    const remove=e.target.closest("[data-remove-project]");if(remove){projects=projects.filter(p=>p.id!==remove.dataset.removeProject);saveProjects();renderProjects();toast("Registo do projeto removido.");}
    const preview=e.target.closest("[data-preview-project]");if(preview){const p=projects.find(x=>x.id===preview.dataset.previewProject);if(p?.html)showPreview(p.name,p.html,[]);else toast("Para pré-visualizar, volta a carregar os ficheiros do projeto.");}
  });
  function setProgress(percent,label){$("uploadProgress").hidden=false;$("progressBar").style.width=percent+"%";$("progressPercent").textContent=percent+"%";$("progressText").textContent=label}
  function finishUpload(name,source,html,fileCount,urls=[]){
    const project={id:crypto.randomUUID?crypto.randomUUID():String(Date.now()),name,source,files:fileCount,createdAt:new Date().toISOString(),html};
    projects.unshift(project);projects=projects.slice(0,30);saveProjects();previewUrls=urls;setProgress(100,"Projeto pronto para pré-visualização");
    $("uploadResult").hidden=false;$("uploadResult").innerHTML=`<strong>✓ ${escapeHtml(name)} foi carregado</strong><p>${fileCount} ficheiro(s) identificados. O projeto foi registado neste navegador.</p><button class="primary small" id="previewNew">Abrir pré-visualização</button> <button class="outline small" id="goSites">Ver projetos</button>`;
    $("previewNew").addEventListener("click",()=>showPreview(name,html,urls));$("goSites").addEventListener("click",()=>navigate("websites"));updateStats();toast("Projeto preparado com sucesso.");
  }
  function showPreview(name,html,urls=[]){currentPreviewUrl=URL.createObjectURL(new Blob([html],{type:"text/html"}));$("previewFrame").src=currentPreviewUrl;$("previewTitle").textContent=name;$("previewMeta").textContent="Pré-visualização local — não publicada na Internet";$("previewModal").classList.add("open");$("previewModal").setAttribute("aria-hidden","false");previewCount++;sessionStorage.setItem("siteforge.preview.count",String(previewCount));updateStats();previewUrls=urls}
  function closePreview(){$("previewModal").classList.remove("open");$("previewModal").setAttribute("aria-hidden","true");$("previewFrame").src="about:blank";if(currentPreviewUrl)URL.revokeObjectURL(currentPreviewUrl);currentPreviewUrl=""}
  $("closePreview").addEventListener("click",closePreview);$("previewModal").addEventListener("click",e=>{if(e.target===$("previewModal"))closePreview()});$("openPreviewTab").addEventListener("click",()=>{if(currentPreviewUrl)window.open(currentPreviewUrl,"_blank","noopener")});
  async function handleFiles(fileList,kind){
    const files=Array.from(fileList||[]);if(!files.length)return;
    $("uploadResult").hidden=true;setProgress(12,"A ler ficheiros…");
    try{
      let html="",name="Meu website",count=files.length,urls=[];
      if(kind==="html"||files.length===1&&/\.html?$/i.test(files[0].name)){
        const f=files[0];html=await f.text();name=f.name.replace(/\.html?$/i,"")||name;
      }else{
        if(kind==="zip"||files[0].name.toLowerCase().endsWith(".zip")){
          if(!window.JSZip)throw new Error("A biblioteca ZIP não carregou. Verifica a ligação à Internet e tenta novamente.");
          const zip=await JSZip.loadAsync(files[0]);const entries=Object.values(zip.files).filter(f=>!f.dir);count=entries.length;setProgress(40,"A extrair ZIP…");
          const map=new Map();for(let i=0;i<entries.length;i++){const f=entries[i];map.set(f.name,await f.async("blob"));if(i%5===0)setProgress(40+Math.round(i/entries.length*40),"A extrair ficheiros…")}
          const entry=Array.from(map.keys()).find(k=>k.toLowerCase()==="index.html")||Array.from(map.keys()).find(k=>k.toLowerCase().endsWith("/index.html"));if(!entry)throw new Error("Não encontrei index.html no ZIP. Inclui o ficheiro de entrada na pasta do website.");
          html=await map.get(entry).text();const base=entry.includes("/")?entry.slice(0,entry.lastIndexOf("/")+1):"";
          for(const [path,blob] of map){const rel=path.startsWith(base)?path.slice(base.length):path;const url=URL.createObjectURL(blob);urls.push(url);const escaped=rel.replace(/[.*+?^${}()|[\]\\]/g,"\\$&");html=html.replace(new RegExp('(["\\'])'+escaped+'(["\\'])',"g"),(m,a,b)=>a+url+b)}
          name=files[0].name.replace(/\.zip$/i,"");
        }else{
          const entry=files.find(f=>f.name.toLowerCase()==="index.html")||files.find(f=>f.name.toLowerCase().endsWith("/index.html"));if(!entry)throw new Error("A pasta selecionada precisa de conter um ficheiro index.html.");
          html=await entry.text();name=entry.webkitRelativePath.split("/")[0]||"Meu website";
          for(const f of files){if(f===entry)continue;const url=URL.createObjectURL(f);urls.push(url);const rel=f.webkitRelativePath.split("/").slice(1).join("/");if(!rel)continue;const escaped=rel.replace(/[.*+?^${}()|[\]\\]/g,"\\$&");html=html.replace(new RegExp('(["\\'])'+escaped+'(["\\'])',"g"),(m,a,b)=>a+url+b)}
        }
      }
      setProgress(90,"A finalizar…");finishUpload(name,kind==="html"?"HTML":kind==="zip"?"ZIP":"Pasta",html,count,urls);
    }catch(err){$("uploadProgress").hidden=true;toast(err.message||"Não foi possível ler o projeto.");}
  }
  $("zipInput").addEventListener("change",e=>handleFiles(e.target.files,"zip"));$("htmlInput").addEventListener("change",e=>handleFiles(e.target.files,"html"));$("folderInput").addEventListener("change",e=>handleFiles(e.target.files,"folder"));
  const dz=$("dropzone");["dragenter","dragover"].forEach(ev=>dz.addEventListener(ev,e=>{e.preventDefault();dz.style.borderColor="#6558e8"}));["dragleave","drop"].forEach(ev=>dz.addEventListener(ev,e=>{e.preventDefault();dz.style.borderColor=""}));dz.addEventListener("drop",e=>{const f=e.dataTransfer.files;const kind=f[0]?.name.toLowerCase().endsWith(".zip")?"zip":f[0]?.name.toLowerCase().endsWith(".html")?"html":"folder";handleFiles(f,kind)});
  $("saveEndpoint").addEventListener("click",()=>{const v=$("cloudEndpoint").value.trim();if(v&&!v.startsWith("https://")){toast("O endpoint deve começar por https://");return}localStorage.setItem(ENDPOINT_KEY,v);$("endpointMessage").textContent=v?"Endpoint guardado neste navegador. A autenticação Firebase e CORS ainda precisam de ser configurados.":"Endpoint removido.";toast("Definição guardada.");});
  $("cloudEndpoint").value=localStorage.getItem(ENDPOINT_KEY)||"";
  $("testEndpoint").addEventListener("click",async()=>{const v=$("cloudEndpoint").value.trim().replace(/\/$/,"");if(!v.startsWith("https://")){toast("Introduz primeiro um endpoint HTTPS válido.");return}const msg=$("endpointMessage");msg.textContent="A testar /health…";try{const r=await fetch(v+"/health");if(!r.ok)throw new Error("HTTP "+r.status);msg.textContent="Ligação de saúde respondeu com sucesso. A publicação ainda exige autenticação Firebase e CORS.";toast("Endpoint respondeu com sucesso.")}catch(err){msg.textContent="Não foi possível confirmar a ligação: "+err.message;toast("Falha no teste do endpoint.")}});
  $("clearProjects").addEventListener("click",()=>{if(confirm("Queres apagar todos os registos de projetos deste navegador?")){projects=[];saveProjects();renderProjects();toast("Registos locais apagados.")}});
  renderProjects();navigate("overview");
})();