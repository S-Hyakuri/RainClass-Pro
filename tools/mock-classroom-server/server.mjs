import http from 'node:http';
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { renderSlidePng } from './png-slide.mjs';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const PORT = Number(process.env.PORT || 8787);
const HOST = process.env.HOST || '0.0.0.0';

// --- Built-in Realistic Simulation Curriculum: Calculus (8 Slides + All 6 Rain Classroom Question Types) ---
const PRESENTATION_ID = 'pres_sim_calc_2026';
const LESSON_ID = '903001';
const CLASSROOM_ID = '13522533';
const COURSE_NAME = '微积分 (A)（仿真教室）';
const TEACHER_NAME = '陈教授（模拟控制台）';

const SIM_SLIDES = [
  {
    index: 1,
    id: 'sim_s1',
    title: '4.1 重要极限与等价无穷小',
    subtitle: 'lim(x→0) sin(x)/x = 1 与洛必达法则',
    pngHeadline: 'CALCULUS 01',
    pngSubline: 'LIMITS AND L HOPITAL',
    accentRgb: [13, 148, 136],
  },
  {
    index: 2,
    id: 'sim_s2',
    title: '随堂测验 1 · 单选题',
    subtitle: '第一重要极限计算 lim(x→0) sin(3x)/x',
    pngHeadline: 'QUIZ SINGLE',
    pngSubline: 'LIMIT SIN(3X) OVER X',
    accentRgb: [217, 119, 6],
    problem: {
      problemId: 'sim_prob_single',
      problemType: 1,
      body: '【单选】计算极限 lim(x→0) (sin 3x) / x 的值为？',
      score: 200,
      options: [
        { key: 'A', value: '0' },
        { key: 'B', value: '1' },
        { key: 'C', value: '3' },
        { key: 'D', value: '1/3' },
      ],
    },
  },
  {
    index: 3,
    id: 'sim_s3',
    title: '随堂测验 2 · 多选题',
    subtitle: '罗尔中值定理（Rolle）适用条件辨析',
    pngHeadline: 'QUIZ MULTI',
    pngSubline: 'ROLLE THEOREM CHECK',
    accentRgb: [109, 74, 255],
    problem: {
      problemId: 'sim_prob_multi',
      problemType: 2,
      body: '【多选】以下哪些函数在闭区间 [-1, 1] 上满足罗尔中值定理的全部条件？',
      score: 300,
      options: [
        { key: 'A', value: 'f(x) = x²' },
        { key: 'B', value: 'f(x) = |x|' },
        { key: 'C', value: 'f(x) = cos(πx)' },
        { key: 'D', value: 'f(x) = x³ - x' },
      ],
    },
  },
  {
    index: 4,
    id: 'sim_s4',
    title: '随堂测验 3 · 判断题',
    subtitle: '可导性与连续性的充要关系',
    pngHeadline: 'QUIZ JUDGE',
    pngSubline: 'DERIVATIVE VS CONTINUOUS',
    accentRgb: [2, 132, 199],
    problem: {
      problemId: 'sim_prob_judge',
      problemType: 1,
      type: 'Judgement',
      body: '【判断】若函数 f(x) 在点 x₀ 处可导，则 f(x) 在点 x₀ 处必定连续。',
      score: 100,
      options: [
        { key: 'true', value: '正确' },
        { key: 'false', value: '错误' },
      ],
    },
  },
  {
    index: 5,
    id: 'sim_s5',
    title: '随堂测验 4 · 填空题',
    subtitle: '复合函数求导与基本定积分计算',
    pngHeadline: 'QUIZ FILL',
    pngSubline: 'DERIVATIVE AND INTEGRAL',
    accentRgb: [5, 150, 105],
    problem: {
      problemId: 'sim_prob_fill',
      problemType: 4,
      body: "【填空】函数 f(x) = e^(2x) 的导数 f'(x) = [填空1]；定积分 ∫(0→1) 3x² dx 的值为 [填空2]。",
      score: 200,
      blanks: [{ id: 1 }, { id: 2 }],
    },
  },
  {
    index: 6,
    id: 'sim_s6',
    title: '随堂测验 5 · 主观题',
    subtitle: '简述牛顿-莱布尼茨公式核心意义',
    pngHeadline: 'QUIZ SUBJECTIVE',
    pngSubline: 'NEWTON LEIBNIZ FORMULA',
    accentRgb: [219, 39, 119],
    problem: {
      problemId: 'sim_prob_subjective',
      problemType: 5,
      body: '【主观】请用 1~2 句话简述牛顿-莱布尼茨公式（微积分基本定理）的核心意义。',
      score: 500,
    },
  },
  {
    index: 7,
    id: 'sim_s7',
    title: '随堂测验 6 · 课堂投票',
    subtitle: '匿名习题课专题投票反馈',
    pngHeadline: 'QUIZ VOTE',
    pngSubline: 'CALCULUS REVIEW POLL',
    accentRgb: [37, 85, 212],
    problem: {
      problemId: 'sim_prob_vote',
      problemType: 3,
      anonymous: true,
      body: '【投票】下节微积分习题课大家希望优先精讲哪部分专题？',
      score: 0,
      options: [
        { key: 'A', value: '洛必达法则与泰勒展开求极限' },
        { key: 'B', value: '换元法与分部积分技巧' },
        { key: 'C', value: '中值定理辅助函数构造' },
        { key: 'D', value: '常微分方程求解综合' },
      ],
    },
  },
  {
    index: 8,
    id: 'sim_s8',
    title: '4.5 本章微分与积分公式总结',
    subtitle: '重要极限 / 中值定理 / 牛顿-莱布尼茨 / 分部积分',
    pngHeadline: 'CALCULUS 08',
    pngSubline: 'CHAPTER FORMULA SUMMARY',
    accentRgb: [37, 85, 212],
  },
];

// --- Mutable Live Classroom Simulator State ---
const state = {
  lessonActive: true,
  lessonId: LESSON_ID,
  presentationId: PRESENTATION_ID,
  currentSlideIndex: 1,
  authVersion: 1,
  // Unlocked problems state: Map<problemId, { problemId, slideIndex, unlockedAtMs, limitSeconds, closed }>
  unlockedProblems: new Map(),
  activeProblemId: null,
  // Fault injection controls
  clockOffsetSeconds: 0,
  presentationFetchDelayMs: 0,
  raceHideProblemId: null,
  raceHiddenRemainingFetches: 0,
  // Diagnostics
  submissions: [],
  eventLog: [],
};

/** @type {Set<{ id: number, socket: import('node:net').Socket, connectedAt: number, lastHello: any }>} */
const wsClients = new Set();
let wsIdSeq = 1;

function simNowMs() {
  return Date.now() + state.clockOffsetSeconds * 1000;
}

function logEvent(type, detail) {
  const entry = {
    time: new Date().toLocaleTimeString('zh-CN', { hour12: false }),
    type,
    detail,
  };
  state.eventLog.unshift(entry);
  if (state.eventLog.length > 80) state.eventLog.length = 80;
  console.log(`[${entry.time}] [${type}] ${detail}`);
}

function currentAuthToken() {
  return `sim_jwt_auth_v${state.authVersion}_030`;
}

// --- Zero-Dependency RFC 6455 WebSocket Framing ---
function wsEncodeTextFrame(text) {
  const payload = Buffer.from(text, 'utf8');
  const len = payload.length;
  let header;
  if (len < 126) {
    header = Buffer.alloc(2);
    header[0] = 0x81; // FIN + text opcode
    header[1] = len;
  } else if (len < 65536) {
    header = Buffer.alloc(4);
    header[0] = 0x81;
    header[1] = 126;
    header.writeUInt16BE(len, 2);
  } else {
    header = Buffer.alloc(10);
    header[0] = 0x81;
    header[1] = 127;
    header.writeBigUInt64BE(BigInt(len), 2);
  }
  return Buffer.concat([header, payload]);
}

function wsEncodeControlFrame(opcode, payload = Buffer.alloc(0)) {
  const header = Buffer.alloc(2);
  header[0] = 0x80 | (opcode & 0x0f);
  header[1] = payload.length & 0x7f;
  return Buffer.concat([header, payload]);
}

function wsSendJson(client, obj) {
  if (client.socket.destroyed) return;
  try {
    client.socket.write(wsEncodeTextFrame(JSON.stringify(obj)));
  } catch {
    // ignore broken pipe
  }
}

function broadcastWs(obj) {
  const frame = wsEncodeTextFrame(JSON.stringify(obj));
  let sent = 0;
  for (const client of wsClients) {
    if (!client.socket.destroyed) {
      try {
        client.socket.write(frame);
        sent++;
      } catch {
        // ignore
      }
    }
  }
  return sent;
}

function buildTimelineArray() {
  const items = [
    {
      type: 'slide',
      pres: state.presentationId,
      si: state.currentSlideIndex,
      dt: simNowMs(),
    },
  ];
  for (const u of state.unlockedProblems.values()) {
    items.push({
      type: 'problem',
      pres: state.presentationId,
      si: u.slideIndex,
      prob: u.problemId,
      limit: u.limitSeconds,
      dt: u.unlockedAtMs,
    });
  }
  return items;
}

function attachWebSocketClient(req, socket) {
  const key = req.headers['sec-websocket-key'];
  if (!key) {
    socket.destroy();
    return;
  }
  const accept = crypto
    .createHash('sha1')
    .update(key + '258EAFA5-E914-47DA-95CA-C5AB0DC85B11')
    .digest('base64');

  socket.write(
    [
      'HTTP/1.1 101 Switching Protocols',
      'Upgrade: websocket',
      'Connection: Upgrade',
      `Sec-WebSocket-Accept: ${accept}`,
      '\r\n',
    ].join('\r\n'),
  );

  const client = {
    id: wsIdSeq++,
    socket,
    connectedAt: Date.now(),
    lastHello: null,
  };
  wsClients.add(client);
  logEvent('WS_OPEN', `学生端 #${client.id} 已建立 WebSocket 连接（当前在线 ${wsClients.size}）`);

  let recvBuf = Buffer.alloc(0);

  socket.on('data', (chunk) => {
    recvBuf = Buffer.concat([recvBuf, chunk]);
    while (recvBuf.length >= 2) {
      const b0 = recvBuf[0];
      const b1 = recvBuf[1];
      const opcode = b0 & 0x0f;
      const masked = (b1 & 0x80) !== 0;
      let payloadLen = b1 & 0x7f;
      let offset = 2;

      if (payloadLen === 126) {
        if (recvBuf.length < 4) return;
        payloadLen = recvBuf.readUInt16BE(2);
        offset = 4;
      } else if (payloadLen === 127) {
        if (recvBuf.length < 10) return;
        payloadLen = Number(recvBuf.readBigUInt64BE(2));
        offset = 10;
      }

      const maskLen = masked ? 4 : 0;
      if (recvBuf.length < offset + maskLen + payloadLen) return;

      const maskKey = masked ? recvBuf.subarray(offset, offset + 4) : null;
      const rawPayload = Buffer.from(recvBuf.subarray(offset + maskLen, offset + maskLen + payloadLen));
      recvBuf = recvBuf.subarray(offset + maskLen + payloadLen);

      if (maskKey) {
        for (let i = 0; i < rawPayload.length; i++) {
          rawPayload[i] ^= maskKey[i % 4];
        }
      }

      if (opcode === 0x8) {
        // Close frame
        try {
          socket.write(wsEncodeControlFrame(0x8, rawPayload.subarray(0, 2)));
        } catch {}
        socket.end();
        return;
      } else if (opcode === 0x9) {
        // Ping -> Pong
        try {
          socket.write(wsEncodeControlFrame(0xA, rawPayload));
        } catch {}
      } else if (opcode === 0x1) {
        // Text frame
        const text = rawPayload.toString('utf8');
        handleWsClientMessage(client, text);
      }
    }
  });

  socket.on('close', () => {
    wsClients.delete(client);
    logEvent('WS_CLOSE', `学生端 #${client.id} 已断开连接（当前在线 ${wsClients.size}）`);
  });

  socket.on('error', () => {
    wsClients.delete(client);
  });
}

function handleWsClientMessage(client, text) {
  let msg;
  try {
    msg = JSON.parse(text);
  } catch {
    return;
  }
  const op = String(msg.op || '').toLowerCase();
  if (op === 'hello') {
    client.lastHello = {
      userid: msg.userid,
      role: msg.role,
      lessonid: msg.lessonid,
      at: Date.now(),
    };
    logEvent('WS_HELLO', `收到学生端 #${client.id} hello 握手 (lesson=${msg.lessonid})，下发当前第 ${state.currentSlideIndex} 页`);
    wsSendJson(client, {
      op: 'hello',
      presentation: state.presentationId,
      si: state.currentSlideIndex,
      unlockedproblem: Array.from(state.unlockedProblems.keys()),
      timeline: buildTimelineArray(),
    });
  } else if (op === 'fetchtimeline') {
    wsSendJson(client, {
      op: 'fetchtimeline',
      presentation: state.presentationId,
      si: state.currentSlideIndex,
      unlockedproblem: Array.from(state.unlockedProblems.keys()),
      timeline: buildTimelineArray(),
    });
  } else if (op === 'ping') {
    wsSendJson(client, { op: 'pong' });
  }
}

// --- HTTP Utilities ---
function sendJson(res, statusCode, payload, extraHeaders = {}) {
  const serverDate = new Date(simNowMs()).toUTCString();
  const body = JSON.stringify(payload);
  res.writeHead(statusCode, {
    'Content-Type': 'application/json; charset=utf-8',
    'Date': serverDate,
    'Access-Control-Allow-Origin': '*',
    'Cache-Control': 'no-store',
    ...extraHeaders,
  });
  res.end(body);
}

function readJsonBody(req) {
  return new Promise((resolve) => {
    const chunks = [];
    req.on('data', (c) => chunks.push(c));
    req.on('end', () => {
      const text = Buffer.concat(chunks).toString('utf8').trim();
      if (!text) return resolve({});
      try {
        resolve(JSON.parse(text));
      } catch {
        resolve({});
      }
    });
  });
}

function resolveOrigin(req) {
  const hostHeader = req.headers.host || `127.0.0.1:${PORT}`;
  return `http://${hostHeader}`;
}

function buildPresentationPayload(req) {
  const origin = resolveOrigin(req);
  const shouldHideProblem = state.raceHideProblemId && state.raceHiddenRemainingFetches > 0;
  if (shouldHideProblem) {
    state.raceHiddenRemainingFetches -= 1;
    logEvent(
      'FAULT_RACE',
      `presentation/fetch 故意隐藏题目 ${state.raceHideProblemId}（剩余隐藏次数 ${state.raceHiddenRemainingFetches}），检验 App pendingUnlocks 重放！`,
    );
  }

  const slides = SIM_SLIDES.map((s) => {
    const omitThisProblem = shouldHideProblem && s.problem && s.problem.problemId === state.raceHideProblemId;
    const item = {
      index: s.index,
      id: s.id,
      width: 960,
      height: 540,
      cover: `${origin}/mock-slides/${s.index}.png`,
      thumbnail: `${origin}/mock-slides/${s.index}.png`,
      shapes: [
        { text: s.title },
        { text: s.subtitle },
      ],
    };
    if (s.problem && !omitThisProblem) {
      item.problem = s.problem;
    }
    return item;
  });

  if (state.raceHiddenRemainingFetches <= 0) {
    state.raceHideProblemId = null;
  }

  return {
    code: 0,
    msg: 'success',
    data: {
      id: state.presentationId,
      title: '第 4 章 极限、导数与定积分（本地仿真课件）',
      width: 960,
      height: 540,
      slides,
    },
  };
}

function handleSubmission(req, body, viaRetry) {
  const authHeader = req.headers['authorization'] || '';
  const items = viaRetry ? (Array.isArray(body.problems) ? body.problems : []) : [body];
  const now = simNowMs();

  for (const item of items) {
    const problemId = String(item.problemId || '');
    const unlocked = state.unlockedProblems.get(problemId);

    if (unlocked && unlocked.closed) {
      logEvent('SUBMIT_REJECT', `拒绝提交 ${problemId}（老师已结束收题）`);
      return { status: 200, payload: { code: 50009, msg: '老师已结束收题，无法再提交' } };
    }

    if (!viaRetry && unlocked && unlocked.limitSeconds > 0) {
      const deadline = unlocked.unlockedAtMs + unlocked.limitSeconds * 1000;
      if (now > deadline) {
        logEvent('SUBMIT_OVERDUE', `正常提交 ${problemId} 已超时，返回 50003 触发超时补交校验`);
        return { status: 200, payload: { code: 50003, msg: '答题已超时，请使用超时补交 (retry)' } };
      }
    }

    const record = {
      id: state.submissions.length + 1,
      time: new Date().toLocaleTimeString('zh-CN', { hour12: false }),
      endpoint: viaRetry ? '/api/v3/lesson/problem/retry' : '/api/v3/lesson/problem/answer',
      viaRetry,
      problemId,
      problemType: item.problemType,
      dt: item.dt,
      result: item.result,
      hasAuth: Boolean(authHeader),
      authPreview: authHeader ? `${authHeader.slice(0, 26)}...` : 'MISSING',
    };
    state.submissions.unshift(record);
    if (state.submissions.length > 50) state.submissions.length = 50;
    logEvent(
      viaRetry ? 'PROBLEM_RETRY' : 'PROBLEM_ANSWER',
      `收到答卷 ${problemId} (type=${item.problemType}) result=${JSON.stringify(item.result)} auth=${record.hasAuth}`,
    );
  }

  return { status: 200, payload: { code: 0, msg: viaRetry ? 'retry ok' : 'ok', data: { accepted: items.length } } };
}

// --- Main HTTP Server ---
const server = http.createServer(async (req, res) => {
  const url = new URL(req.url || '/', `http://127.0.0.1:${PORT}`);
  const pathname = url.pathname;

  if (req.method === 'OPTIONS') {
    res.writeHead(204, {
      'Access-Control-Allow-Origin': '*',
      'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
      'Access-Control-Allow-Headers': 'Content-Type, Authorization, X-CSRFToken, xtbz',
    });
    res.end();
    return;
  }

  // --- Teacher Console UI & Control API ---
  if (pathname === '/' || pathname === '/teacher') {
    const html = fs.readFileSync(path.join(__dirname, 'teacher.html'), 'utf8');
    res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
    res.end(html);
    return;
  }

  if (pathname === '/teacher/api/state') {
    const activeProb = state.activeProblemId ? state.unlockedProblems.get(state.activeProblemId) : null;
    sendJson(res, 200, {
      lessonActive: state.lessonActive,
      lessonId: state.lessonId,
      courseName: COURSE_NAME,
      currentSlideIndex: state.currentSlideIndex,
      totalSlides: SIM_SLIDES.length,
      wsClientCount: wsClients.size,
      clockOffsetSeconds: state.clockOffsetSeconds,
      presentationFetchDelayMs: state.presentationFetchDelayMs,
      authVersion: state.authVersion,
      activeProblem: activeProb
        ? {
            ...activeProb,
            remainingSeconds:
              activeProb.limitSeconds <= 0
                ? null
                : Math.max(0, Math.ceil((activeProb.unlockedAtMs + activeProb.limitSeconds * 1000 - simNowMs()) / 1000)),
          }
        : null,
      slides: SIM_SLIDES.map((s) => ({
        index: s.index,
        title: s.title,
        subtitle: s.subtitle,
        problem: s.problem || null,
      })),
      submissions: state.submissions,
      eventLog: state.eventLog,
    });
    return;
  }

  if (pathname === '/teacher/api/lesson/start' && req.method === 'POST') {
    state.lessonActive = true;
    state.unlockedProblems.clear();
    state.activeProblemId = null;
    state.currentSlideIndex = 1;
    logEvent('TEACHER', `老师开启仿真授课（Lesson #${state.lessonId}）`);
    sendJson(res, 200, { ok: true });
    return;
  }

  if (pathname === '/teacher/api/lesson/stop' && req.method === 'POST') {
    state.lessonActive = false;
    const n = broadcastWs({ op: 'lessonfinished', lessonid: state.lessonId });
    logEvent('TEACHER', `老师点击下课，已向 ${n} 个学生端推送 lessonfinished`);
    sendJson(res, 200, { ok: true, notified: n });
    return;
  }

  if (pathname === '/teacher/api/slide/goto' && req.method === 'POST') {
    const body = await readJsonBody(req);
    const idx = Math.max(1, Math.min(SIM_SLIDES.length, Number(body.slideIndex || 1)));
    state.currentSlideIndex = idx;
    const n = broadcastWs({
      op: 'showpresentation',
      presentation: state.presentationId,
      si: idx,
    });
    logEvent('TEACHER', `翻页至第 ${idx}/${SIM_SLIDES.length} 页（已推送 ${n} 个学生端）`);
    sendJson(res, 200, { ok: true, slideIndex: idx, notified: n });
    return;
  }

  if (pathname === '/teacher/api/problem/unlock' && req.method === 'POST') {
    const body = await readJsonBody(req);
    const problemId = String(body.problemId || 'sim_prob_single');
    const slide = SIM_SLIDES.find((s) => s.problem && s.problem.problemId === problemId);
    if (!slide) {
      sendJson(res, 404, { error: 'Unknown problemId' });
      return;
    }
    const limitSeconds = body.limitSeconds !== undefined ? Number(body.limitSeconds) : 60;
    const injectRace = Boolean(body.injectRaceCondition);
    const unlockedAtMs = simNowMs();

    state.lessonActive = true;
    state.currentSlideIndex = slide.index;
    state.activeProblemId = problemId;
    state.unlockedProblems.set(problemId, {
      problemId,
      slideIndex: slide.index,
      unlockedAtMs,
      limitSeconds,
      closed: false,
    });

    if (injectRace) {
      // Simulate classic race condition: force client to refetch presentation where fetch #1 omits the problem!
      state.raceHideProblemId = problemId;
      state.raceHiddenRemainingFetches = 1;
      state.presentationId = `pres_sim_race_${Date.now() % 10000}`;
      logEvent('FAULT_RACE', `已启用竞态注入！新课件ID=${state.presentationId}，先发 unlockproblem 再延迟返回题目`);
    }

    const n = broadcastWs({
      op: 'unlockproblem',
      lessonid: state.lessonId,
      problem: {
        prob: problemId,
        pres: state.presentationId,
        sid: slide.index,
        limit: limitSeconds,
        dt: unlockedAtMs,
      },
    });
    logEvent('TEACHER', `推送随堂题 ${problemId} (第 ${slide.index} 页, 限时 ${limitSeconds <= 0 ? '不限时' : limitSeconds + 's'}, 竞态=${injectRace}) -> ${n} 端`);
    sendJson(res, 200, { ok: true, notified: n });
    return;
  }

  if (pathname === '/teacher/api/problem/extend' && req.method === 'POST') {
    const body = await readJsonBody(req);
    const extra = Number(body.extraSeconds || 15);
    const active = state.activeProblemId ? state.unlockedProblems.get(state.activeProblemId) : null;
    if (active) {
      active.limitSeconds = (active.limitSeconds || 0) + extra;
      active.closed = false;
      const n = broadcastWs({
        op: 'extendtime',
        problem: {
          prob: active.problemId,
          extend: extra,
          newLimit: active.limitSeconds,
        },
      });
      logEvent('TEACHER', `为题目 ${active.problemId} 延时 +${extra}s（新限时 ${active.limitSeconds}s）-> ${n} 端`);
    }
    sendJson(res, 200, { ok: true });
    return;
  }

  if (pathname === '/teacher/api/problem/expire-now' && req.method === 'POST') {
    const active = state.activeProblemId ? state.unlockedProblems.get(state.activeProblemId) : null;
    if (active) {
      active.limitSeconds = Math.max(10, active.limitSeconds || 30);
      active.unlockedAtMs = simNowMs() - (active.limitSeconds + 5) * 1000;
      active.closed = false;
      // Push updated unlock timestamp so client countdown immediately flips to overdue (retry mode!)
      broadcastWs({
        op: 'unlockproblem',
        lessonid: state.lessonId,
        problem: {
          prob: active.problemId,
          pres: state.presentationId,
          sid: active.slideIndex,
          limit: active.limitSeconds,
          dt: active.unlockedAtMs,
        },
      });
      logEvent('FAULT_OVERDUE', `已将当前题 ${active.problemId} 设为「已超时但未收题」，现在在手机提交将命中 /problem/retry！`);
    }
    sendJson(res, 200, { ok: true });
    return;
  }

  if (pathname === '/teacher/api/problem/finish' && req.method === 'POST') {
    const active = state.activeProblemId ? state.unlockedProblems.get(state.activeProblemId) : null;
    if (active) {
      active.closed = true;
      const n = broadcastWs({
        op: 'problemfinished',
        problem: { prob: active.problemId },
      });
      logEvent('TEACHER', `已结束收题 ${active.problemId} -> ${n} 端`);
    }
    sendJson(res, 200, { ok: true });
    return;
  }

  if (pathname === '/teacher/api/fault/clock-offset' && req.method === 'POST') {
    const body = await readJsonBody(req);
    state.clockOffsetSeconds = Math.max(-60, Math.min(60, Number(body.offsetSeconds || 0)));
    logEvent('FAULT_CLOCK', `HTTP Date 响应头时钟偏移已设为 ${state.clockOffsetSeconds >= 0 ? '+' : ''}${state.clockOffsetSeconds}s`);
    sendJson(res, 200, { ok: true, clockOffsetSeconds: state.clockOffsetSeconds });
    return;
  }

  if (pathname === '/teacher/api/fault/fetch-delay' && req.method === 'POST') {
    const body = await readJsonBody(req);
    state.presentationFetchDelayMs = Math.max(0, Math.min(10000, Number(body.delayMs || 0)));
    logEvent('FAULT_DELAY', `presentation/fetch 人为延迟已设为 ${state.presentationFetchDelayMs}ms`);
    sendJson(res, 200, { ok: true });
    return;
  }

  if (pathname === '/teacher/api/fault/drop-ws' && req.method === 'POST') {
    let count = 0;
    for (const client of Array.from(wsClients)) {
      try {
        const closePayload = Buffer.alloc(2);
        closePayload.writeUInt16BE(1011, 0);
        client.socket.write(wsEncodeControlFrame(0x8, closePayload));
        client.socket.destroy();
        count++;
      } catch {}
    }
    logEvent('FAULT_DROP_WS', `已强行掐断 ${count} 个学生端 WebSocket，观察 App 指数退避自动重连！`);
    sendJson(res, 200, { ok: true, dropped: count });
    return;
  }

  if (pathname === '/teacher/api/fault/rotate-auth' && req.method === 'POST') {
    state.authVersion += 1;
    logEvent('FAULT_AUTH', `已轮换服务端 Set-Auth 令牌版本 -> v${state.authVersion}`);
    sendJson(res, 200, { ok: true, authVersion: state.authVersion });
    return;
  }

  if (pathname === '/teacher/api/submissions/clear' && req.method === 'POST') {
    state.submissions = [];
    sendJson(res, 200, { ok: true });
    return;
  }

  // --- Dynamic PNG Slide Images ---
  const slideMatch = pathname.match(/^\/mock-slides\/(\d+)\.png$/);
  if (slideMatch) {
    const pageIdx = Number(slideMatch[1]);
    const slide = SIM_SLIDES.find((s) => s.index === pageIdx) || SIM_SLIDES[0];
    const png = renderSlidePng({
      pageIndex: slide.index,
      totalPages: SIM_SLIDES.length,
      headline: slide.pngHeadline,
      subline: slide.pngSubline,
      accentRgb: slide.accentRgb,
      hasProblem: Boolean(slide.problem),
    });
    res.writeHead(200, {
      'Content-Type': 'image/png',
      'Content-Length': png.length,
      'Cache-Control': 'public, max-age=3600',
    });
    res.end(png);
    return;
  }

  // --- Simulated Rain Classroom v2/v3 REST API ---
  if (pathname === '/api/v3/user/basic-info' || pathname === '/v2/api/web/userinfo') {
    sendJson(res, 200, {
      code: 0,
      msg: 'success',
      data: {
        user_id: 999001,
        name: '仿真测试同学',
        school_number: 'SIM-030',
        university: { id: 2910, name: '本地仿真教室' },
      },
    });
    return;
  }

  if (pathname === '/v2/api/web/courses/list') {
    sendJson(res, 200, {
      errcode: 0,
      data: {
        list: [
          {
            classroom_id: Number(CLASSROOM_ID),
            name: '微积分 2026春-仿真测试班',
            sku_id: 88991,
            term: '202601',
            teacher: { name: TEACHER_NAME },
            course: { id: 98765, name: COURSE_NAME },
          },
          {
            classroom_id: 13522599,
            name: '线代 2026春-01班',
            sku_id: 88992,
            term: '202601',
            teacher: { name: '张教授' },
            course: { id: 98766, name: '线性代数 (A)（离线对照课）' },
          },
        ],
      },
    });
    return;
  }

  if (pathname.startsWith('/v2/api/web/classrooms/')) {
    sendJson(res, 200, {
      errcode: 0,
      data: {
        classroom_id: Number(CLASSROOM_ID),
        name: '微积分 2026春-仿真测试班',
        term: '202601',
        teacher: { name: TEACHER_NAME },
        course: { name: COURSE_NAME },
      },
    });
    return;
  }

  if (pathname === '/api/v3/activities/received/' || pathname === '/api/v3/activities/received') {
    const nowSec = Math.floor(simNowMs() / 1000);
    sendJson(res, 200, {
      code: 0,
      data: {
        has_more: false,
        list: [
          {
            id: 'sim_act_live',
            classroom_id: Number(CLASSROOM_ID),
            course_name: COURSE_NAME,
            type: 14,
            title: state.lessonActive ? '正在授课：第 4 章 极限、导数与定积分' : '上次授课：第 4 章 极限、导数与定积分',
            subtitle: '在 PC 网页模拟老师控制台可实时推题、翻页、注入断网与竞态',
            create_time: nowSec - 60,
          },
          {
            id: 'sim_act_card',
            classroom_id: Number(CLASSROOM_ID),
            course_name: COURSE_NAME,
            type: 2,
            courseware_id: 'sim_card_01',
            title: '第 4 章 微积分预习课件（type=2）',
            count: SIM_SLIDES.length,
            create_time: nowSec - 3600,
          },
        ],
      },
    });
    return;
  }

  if (pathname.startsWith('/v2/api/web/logs/learn/')) {
    const nowSec = Math.floor(simNowMs() / 1000);
    sendJson(res, 200, {
      errcode: 0,
      data: {
        prev_id: -1,
        activities: [
          {
            courseware_id: 'sim_card_01',
            type: 2,
            title: '第 4 章 微积分预习课件（type=2 · 含 2 页重复用于去重验收）',
            count: SIM_SLIDES.length + 2,
            problem_count: 6,
            create_time: nowSec - 3600,
          },
          {
            lesson_id: 'sim_hist_lesson_01',
            courseware_id: 'sim_hist_lesson_01',
            type: 14,
            title: '第 3 章 微分中值定理（type=14 历史课堂回放）',
            count: SIM_SLIDES.length,
            problem_count: 6,
            complete_status: 1,
            create_time: nowSec - 86400 * 2,
          },
        ],
      },
    });
    return;
  }

  if (pathname.startsWith('/v2/api/web/cards/detlist/')) {
    const origin = resolveOrigin(req);
    // Append 2 intentionally identical slides (copies of page 1 & 8) to demonstrate 8x8 perceptual dedup on device
    const expanded = [
      ...SIM_SLIDES.map((s) => ({ ...s, dup: false })),
      { ...SIM_SLIDES[0], index: SIM_SLIDES.length + 1, problem: undefined, dup: true },
      { ...SIM_SLIDES[SIM_SLIDES.length - 1], index: SIM_SLIDES.length + 2, problem: undefined, dup: true },
    ];
    sendJson(res, 200, {
      errcode: 0,
      data: {
        Slides: expanded.map((s) => {
          const imgIdx = s.dup ? (s.index === SIM_SLIDES.length + 1 ? 1 : SIM_SLIDES.length) : s.index;
          return {
            Index: s.index,
            Cover: `${origin}/mock-slides/${imgIdx}.png?token=sim_tok_${s.index}_${Date.now()}`,
            Width: 960,
            Height: 540,
            Shapes: [{ Text: s.title }, { Text: s.subtitle }],
            Problem: s.problem
              ? { ProblemID: s.problem.problemId, Body: s.problem.body }
              : undefined,
          };
        }),
      },
    });
    return;
  }

  if (pathname === '/api/v3/lesson-summary/student') {
    const lessonId = url.searchParams.get('lesson_id') || 'sim_hist_lesson_01';
    logEvent('HISTORY_SUMMARY', `收到历史课堂回放摘要请求 lesson_id=${lessonId}`);
    sendJson(res, 200, {
      code: 0,
      msg: 'success',
      data: {
        lesson: { id: lessonId, title: '第 3 章 微分中值定理（历史课堂回放）' },
        presentations: [
          { id: 'pres_sim_hist_01', title: '第 3 章 历史课堂讲义' },
        ],
      },
    });
    return;
  }

  if (pathname === '/api/v3/lesson-summary/student/presentation') {
    const origin = resolveOrigin(req);
    const pid = url.searchParams.get('presentation_id') || 'pres_sim_hist_01';
    logEvent('HISTORY_SLIDES', `下发历史课堂回放课件 ${pid}（${SIM_SLIDES.length} 页）`);
    sendJson(res, 200, {
      code: 0,
      msg: 'success',
      data: {
        id: pid,
        title: '第 3 章 微分中值定理（历史课堂回放）',
        width: 960,
        height: 540,
        slides: SIM_SLIDES.map((s) => ({
          index: s.index,
          id: `hist_${s.id}`,
          width: 960,
          height: 540,
          cover: `${origin}/mock-slides/${s.index}.png?token=hist_tok_${s.index}`,
          thumbnail: `${origin}/mock-slides/${s.index}.png?token=hist_tok_${s.index}`,
          shapes: [{ text: s.title }, { text: s.subtitle }],
          problem: s.problem || undefined,
        })),
      },
    });
    return;
  }

  if (pathname === '/api/v3/classroom/on-lesson' || pathname === '/api/v3/classroom/on-lesson-upcoming-exam') {
    const classrooms = state.lessonActive
      ? [
          {
            classroomId: Number(CLASSROOM_ID),
            lessonId: state.lessonId,
            courseName: COURSE_NAME,
            teacherName: TEACHER_NAME,
            status: 1,
            startTime: simNowMs() - 120_000,
          },
        ]
      : [];
    sendJson(res, 200, {
      code: 0,
      data: { onLessonClassrooms: classrooms },
    });
    return;
  }

  if (pathname === '/mooc-api/v1/lms/user/user-courses/') {
    sendJson(res, 200, { code: 0, data: { results: [] } });
    return;
  }

  if (pathname === '/api/v3/lesson/checkin' && req.method === 'POST') {
    const body = await readJsonBody(req);
    const token = `sim_lesson_token_${Date.now()}`;
    logEvent('CHECKIN', `收到学生签到 lessonId=${body.lessonId}，下发 Set-Auth v${state.authVersion}`);
    sendJson(
      res,
      200,
      {
        code: 0,
        msg: 'success',
        data: {
          lessonToken: token,
          identityId: 'sim_identity_999001',
          userId: '999001',
        },
      },
      { 'Set-Auth': currentAuthToken() },
    );
    return;
  }

  if (pathname === '/api/v3/lesson/presentation/fetch') {
    const delayMs = state.presentationFetchDelayMs + (state.raceHideProblemId ? 1200 : 0);
    if (delayMs > 0) {
      await new Promise((r) => setTimeout(r, delayMs));
    }
    const payload = buildPresentationPayload(req);
    logEvent('PRESENTATION', `下发课件 ${state.presentationId} (${payload.data.slides.length} 页, delay=${delayMs}ms)`);
    sendJson(res, 200, payload, { 'Set-Auth': currentAuthToken() });
    return;
  }

  if (pathname === '/api/v3/lesson/problem/answer' && req.method === 'POST') {
    const body = await readJsonBody(req);
    const result = handleSubmission(req, body, false);
    sendJson(res, result.status, result.payload);
    return;
  }

  if (pathname === '/api/v3/lesson/problem/retry' && req.method === 'POST') {
    const body = await readJsonBody(req);
    const result = handleSubmission(req, body, true);
    sendJson(res, result.status, result.payload);
    return;
  }

  sendJson(res, 404, { code: 404, msg: `Unknown simulator endpoint: ${pathname}` });
});

server.on('upgrade', (req, socket) => {
  const url = new URL(req.url || '/', `http://127.0.0.1:${PORT}`);
  if (url.pathname.startsWith('/wsapp')) {
    attachWebSocketClient(req, socket);
  } else {
    socket.destroy();
  }
});

server.listen(PORT, HOST, () => {
  console.log('===============================================================');
  console.log(' RainClass Pro 0.3.0 — 本地仿真教室服务端已启动（零外部依赖）');
  console.log(` 模拟老师控制台: http://127.0.0.1:${PORT}/teacher`);
  console.log(` 仿真 API / WS:  http://127.0.0.1:${PORT}/  |  ws://127.0.0.1:${PORT}/wsapp/`);
  console.log(' 真机 USB 直连:   adb reverse tcp:8787 tcp:8787');
  console.log('===============================================================');
  logEvent('BOOT', `仿真教室监听在 ${HOST}:${PORT}，默认已开启仿真课堂 Lesson #${state.lessonId}`);
});
