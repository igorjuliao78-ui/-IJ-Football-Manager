const http = require('http');
const express = require('express');
const cors = require('cors');
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const { Pool } = require('pg');
const { Server } = require('socket.io');

const app = express();
const server = http.createServer(app);
const io = new Server(server, { cors: { origin: process.env.CORS_ORIGIN?.split(',') || '*' } });
const PORT = process.env.PORT || 3000;
const JWT_SECRET = process.env.JWT_SECRET || (process.env.NODE_ENV === 'production' ? null : 'local-development-secret-change-me');
if (!JWT_SECRET) throw new Error('JWT_SECRET é obrigatório em produção');
const pool = process.env.DATABASE_URL ? new Pool({ connectionString: process.env.DATABASE_URL, ssl: process.env.DATABASE_URL.includes('localhost') ? false : { rejectUnauthorized: false } }) : null;
app.use(cors()); app.use(express.json({ limit: '32kb' }));
const liveMatches = new Map();
const formations = new Set(['4-2-3-1','4-3-3','4-4-2','3-5-2','5-3-2']);
const tactics = new Set(['counter','possession','high_press','wide','low_block']);
const auth = (req,res,next) => { try { const token=(req.headers.authorization||'').replace(/^Bearer\s+/,''); req.user=jwt.verify(token,JWT_SECRET); next(); } catch { res.status(401).json({error:'Sessão inválida'}); } };
const dbRequired = (req,res,next) => { if(!pool) return res.status(503).json({error:'Banco não configurado. Defina DATABASE_URL.'}); next(); };
app.get('/health', (_,res)=>res.json({name:'IJ Football Manager API',status:'ok',version:'0.1.0',database:!!pool}));

app.post('/auth/register', dbRequired, async (req,res)=>{
  try {
    const {email,password,managerName}=req.body||{};
    if(!email || !/^\S+@\S+\.\S+$/.test(email) || !password || password.length<8 || !managerName) return res.status(400).json({error:'Informe nome, e-mail válido e senha com pelo menos 8 caracteres.'});
    const hash=await bcrypt.hash(password,12);
    const q=await pool.query('INSERT INTO users(email,password_hash,manager_name) VALUES($1,$2,$3) RETURNING id,email,manager_name',[email.toLowerCase(),hash,managerName]);
    const user=q.rows[0]; const token=jwt.sign({sub:user.id,email:user.email},JWT_SECRET,{expiresIn:'14d'});
    res.status(201).json({user,token});
  } catch(e) { res.status(e.code==='23505'?409:500).json({error:e.code==='23505'?'E-mail já cadastrado':'Falha ao criar conta'}); }
});
app.post('/auth/login', dbRequired, async (req,res)=>{
  const {email,password}=req.body||{}; const q=await pool.query('SELECT id,email,password_hash,manager_name FROM users WHERE email=$1',[String(email||'').toLowerCase()]);
  if(!q.rowCount || !await bcrypt.compare(password||'',q.rows[0].password_hash)) return res.status(401).json({error:'E-mail ou senha incorretos'});
  const u=q.rows[0]; delete u.password_hash; res.json({user:u,token:jwt.sign({sub:u.id,email:u.email},JWT_SECRET,{expiresIn:'14d'})});
});
app.post('/clubs', auth, dbRequired, async (req,res)=>{
  const {name}=req.body||{}; if(!name || name.trim().length<3 || name.length>32) return res.status(400).json({error:'Nome do clube deve ter de 3 a 32 caracteres.'});
  const client=await pool.connect();
  try {
    await client.query('BEGIN');
    const q=await client.query(`INSERT INTO clubs(owner_id,name,division,budget) VALUES($1,$2,4,1250000) RETURNING *`,[req.user.sub,name.trim()]);
    const club=q.rows[0];
    const squad=[
      ['Caio Mendes','GK',61,24],['Bruno Reis','CB',59,25],['Luan Costa','CB',57,21],['Matheus Lima','RB',58,22],['Renan Alves','LB',56,20],
      ['Diego Rocha','DM',62,26],['Pedro Nunes','CM',60,23],['Yuri Santos','AM',63,21],['André Luiz','RW',64,22],['Lucas Melo','LW',61,20],['João Vitor','ST',65,24],
      ['Felipe Martins','GK',54,19],['Rafael Pires','ST',55,18],['Igor Freitas','DM',56,20],['Samuel Barros','CB',57,29],['Davi Oliveira','CM',55,19],['Gabriel Souza','RW',54,18],['Vitor Henrique','LB',53,21]
    ];
    for(let i=0;i<squad.length;i++){const p=squad[i]; await client.query('INSERT INTO players(club_id,full_name,position,overall,age,is_starter) VALUES($1,$2,$3,$4,$5,$6)',[club.id,p[0],p[1],p[2],p[3],i<11]);}
    await client.query('COMMIT'); res.status(201).json(club);
  } catch(e){await client.query('ROLLBACK');res.status(e.code==='23505'?409:500).json({error:e.code==='23505'?'Você já possui um clube':'Não foi possível criar o clube'});}
  finally{client.release();}
});
app.get('/me', auth, dbRequired, async (req,res)=>{
  const [u,c]=await Promise.all([pool.query('SELECT id,email,manager_name FROM users WHERE id=$1',[req.user.sub]),pool.query('SELECT * FROM clubs WHERE owner_id=$1 ORDER BY created_at LIMIT 1',[req.user.sub])]);
  res.json({user:u.rows[0],club:c.rows[0]||null});
});
app.get('/clubs/:id/players', auth, dbRequired, async (req,res)=>{
  const own=await pool.query('SELECT id FROM clubs WHERE id=$1 AND owner_id=$2',[req.params.id,req.user.sub]);
  if(!own.rowCount) return res.status(404).json({error:'Clube não encontrado'});
  const q=await pool.query('SELECT id,full_name,position,overall,age,morale,fitness,market_value,is_starter FROM players WHERE club_id=$1 ORDER BY is_starter DESC,position,overall DESC',[req.params.id]);
  res.json({players:q.rows});
});
app.get('/leagues', auth, dbRequired, async (req,res)=>{
  const q=await pool.query(`SELECT l.id,l.name,l.is_private,l.invite_code,c.name AS club_name,COUNT(m.club_id)::int AS members FROM leagues l JOIN clubs c ON c.id=l.owner_club_id LEFT JOIN league_members m ON m.league_id=l.id WHERE l.is_private=false GROUP BY l.id,c.name ORDER BY l.created_at DESC LIMIT 50`);
  res.json({leagues:q.rows});
});

app.put('/clubs/:id/tactics', auth, dbRequired, async (req,res)=>{
  const {formation,tactic}=req.body||{}; if(!formations.has(formation)||!tactics.has(tactic)) return res.status(400).json({error:'Formação ou estilo tático inválido.'});
  const q=await pool.query('UPDATE clubs SET formation=$1,tactic=$2 WHERE id=$3 AND owner_id=$4 RETURNING *',[formation,tactic,req.params.id,req.user.sub]);
  if(!q.rowCount) return res.status(404).json({error:'Clube não encontrado'}); res.json(q.rows[0]);
});
app.post('/leagues', auth, dbRequired, async (req,res)=>{
  const {name,isPrivate=false}=req.body||{}; if(!name || name.length>48) return res.status(400).json({error:'Nome de liga inválido'});
  const club=await pool.query('SELECT id FROM clubs WHERE owner_id=$1 LIMIT 1',[req.user.sub]); if(!club.rowCount) return res.status(400).json({error:'Crie um clube primeiro'});
  const code=isPrivate?require('crypto').randomBytes(4).toString('hex').toUpperCase():null;
  const client=await pool.connect();
  try {
    await client.query('BEGIN');
    const q=await client.query('INSERT INTO leagues(owner_club_id,name,is_private,invite_code) VALUES($1,$2,$3,$4) RETURNING *',[club.rows[0].id,name.trim(),isPrivate,code]);
    await client.query('INSERT INTO league_members(league_id,club_id) VALUES($1,$2) ON CONFLICT DO NOTHING',[q.rows[0].id,club.rows[0].id]);
    await client.query('COMMIT'); res.status(201).json(q.rows[0]);
  } catch(e) { await client.query('ROLLBACK'); res.status(500).json({error:'Não foi possível criar a liga'}); }
  finally { client.release(); }
});
app.post('/leagues/:id/join', auth, dbRequired, async (req,res)=>{
  const club=await pool.query('SELECT id FROM clubs WHERE owner_id=$1 LIMIT 1',[req.user.sub]); if(!club.rowCount) return res.status(400).json({error:'Crie um clube primeiro'});
  const league=await pool.query('SELECT id FROM leagues WHERE id=$1 AND (is_private=false OR invite_code=$2)',[req.params.id,req.body?.inviteCode||null]); if(!league.rowCount) return res.status(404).json({error:'Liga não encontrada ou código inválido'});
  await pool.query('INSERT INTO league_members(league_id,club_id) VALUES($1,$2) ON CONFLICT DO NOTHING',[league.rows[0].id,club.rows[0].id]); res.json({joined:true});
});

function makeMatch(id, home, away) { return {id,home,away,minute:0,score:{home:0,away:0},status:'live',events:[],tactics:{home:'counter',away:'counter'},lastUpdate:Date.now()}; }
function tick(m) {
  if(m.status!=='live') return;
  m.minute=Math.min(90,m.minute+1);
  const homeChance=0.025+(m.tactics.home==='high_press'?0.012:0)+(m.tactics.home==='possession'?0.006:0);
  const awayChance=0.023+(m.tactics.away==='high_press'?0.012:0)+(m.tactics.away==='possession'?0.006:0);
  if(Math.random()<homeChance){m.score.home++;m.events.push({minute:m.minute,team:'home',type:'goal'});}
  if(Math.random()<awayChance){m.score.away++;m.events.push({minute:m.minute,team:'away',type:'goal'});}
  if(m.minute>=90)m.status='finished';
  m.lastUpdate=Date.now();
}
io.on('connection', socket=>{
  socket.on('match:watch', ({matchId})=>{ if(liveMatches.has(matchId)){socket.join(matchId);socket.emit('match:state',liveMatches.get(matchId));} });
  socket.on('match:tactic', ({matchId,team,tactic},ack=()=>{})=>{
    const m=liveMatches.get(matchId); if(!m||!['home','away'].includes(team)||!tactics.has(tactic)) return ack({ok:false,error:'Comando inválido'});
    m.tactics[team]=tactic; io.to(matchId).emit('match:event',{type:'tactic',team,tactic,minute:m.minute}); ack({ok:true});
  });
});
setInterval(()=>{for(const [id,m] of liveMatches){tick(m);io.to(id).emit('match:state',m);if(m.status==='finished')setTimeout(()=>liveMatches.delete(id),60000);}},1000).unref();
// Endpoint interno para smoke test/demo; produção deve criar jogos a partir de calendário autenticado.
app.post('/dev/matches', (req,res)=>{if(process.env.NODE_ENV==='production')return res.sendStatus(404);const id=require('crypto').randomUUID();const m=makeMatch(id,req.body?.home||'Atlético do Vale',req.body?.away||'União Serrana');liveMatches.set(id,m);res.status(201).json(m);});
app.get('/dev/matches/:id', (req,res)=>{const m=liveMatches.get(req.params.id);m?res.json(m):res.sendStatus(404);});
server.listen(PORT,()=>console.log(`IJ Football Manager API listening on ${PORT}`));
