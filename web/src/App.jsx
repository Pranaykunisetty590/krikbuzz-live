
import React, { useEffect, useRef, useState } from 'react';

const API = '/api';
const WS = `${window.location.protocol === 'https:' ? 'wss:' : 'ws:'}//${window.location.host}/ws`;

export default function App() {
  const [score, setScore] = useState({
    runs: 0,
    wickets: 0,
    overs: '0.0',
    innings: 1,
    displayInnings: 1,
    battingTeam: 'India',
    runRate: 0,
    legalBalls: 0
  });

  const [balls, setBalls] = useState([]);
  const [chat, setChat] = useState([]);
  const [leaderboard, setLeaderboard] = useState([]);
  const [token, setToken] = useState(localStorage.getItem('token') || '');

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [name, setName] = useState('Cricket Fan');
  const [msg, setMsg] = useState('');
  const [question, setQuestion] = useState('');
  const [answer, setAnswer] = useState('');
  const [notice, setNotice] = useState('');
  const [connection, setConnection] = useState('Connecting...');

  const [predictionBucket, setPredictionBucket] = useState('6-10');
  const [predictionStatus, setPredictionStatus] = useState('');
  const [predictionLoading, setPredictionLoading] = useState(false);

  const lastSeq = useRef(0);
  const inningsTracker = useRef({
    innings: null,
    balls: 0
  });

  async function request(url, options = {}) {
    const response = await fetch(url, options);

    if (!response.ok) {
      const error = await response.json().catch(() => ({}));
      throw new Error(error.error || `Request failed: ${response.status}`);
    }

    return response.json();
  }

  function formatOvers(legalBalls) {
    return `${Math.floor(legalBalls / 6)}.${legalBalls % 6}`;
  }

  function formatBallOver(legalBallNumber) {
    const over = Math.floor((legalBallNumber - 1) / 6);
    const ball = ((legalBallNumber - 1) % 6) + 1;
    return `${over}.${ball}`;
  }

  function getDisplayInnings(internalInnings) {
    return ((Number(internalInnings) - 1) % 2) + 1;
  }

  function scoreFromFeed(feed, fallback) {
    if (!feed.length) return fallback;

    const latest = feed[feed.length - 1];

    const inningsBalls = feed.filter(
      ball => Number(ball.innings) === Number(latest.innings)
    ).length;

    inningsTracker.current = {
      innings: latest.innings,
      balls: inningsBalls
    };

    return {
      ...fallback,
      runs: latest.totalRuns,
      wickets: latest.wickets,
      innings: latest.innings,
      displayInnings:
        latest.displayInnings ?? getDisplayInnings(latest.innings),
      battingTeam: latest.innings % 2 === 1 ? 'India' : 'Australia',
      overs: formatOvers(inningsBalls),
      legalBalls: inningsBalls,
      runRate: inningsBalls
        ? Math.round((latest.totalRuns * 6 / inningsBalls) * 100) / 100
        : 0
    };
  }

  function addDisplayOvers(feed) {
    const counters = {};

    return feed.map(ball => {
      const innings = Number(ball.innings);
      counters[innings] = (counters[innings] || 0) + 1;

      return {
        ...ball,
        displayInnings:
          ball.displayInnings ?? getDisplayInnings(innings),
        displayOver: formatBallOver(counters[innings])
      };
    });
  }

  async function load() {
    try {
      const [match, feedData, messages, rankings] = await Promise.all([
        request(API + '/matches/demo'),
        request(API + '/matches/demo/balls?since=0'),
        request(API + '/matches/demo/chat'),
        request(API + '/matches/demo/leaderboard')
      ]);

      const feed = Array.isArray(feedData.balls) ? feedData.balls : [];
      const sorted = [...feed].sort(
        (a, b) => Number(a.seq) - Number(b.seq)
      );

      if (sorted.length > 0) {
        const latest = sorted[sorted.length - 1];

        if (Number(latest.seq) >= lastSeq.current) {
          lastSeq.current = Number(latest.seq);
          setScore(scoreFromFeed(sorted, match));
          setBalls(addDisplayOvers(sorted).slice(-10).reverse());
        }
      } else {
        setScore({
          ...match,
          displayInnings:
            match.displayInnings ?? getDisplayInnings(match.innings || 1)
        });
        setBalls([]);
      }

      setChat(Array.isArray(messages) ? messages.slice(-8).reverse() : []);
      setLeaderboard(Array.isArray(rankings) ? rankings.slice(0, 10) : []);
      setNotice('');
    } catch (error) {
      setNotice(error.message);
    }
  }

  useEffect(() => {
    let socket;
    let reconnectTimer;
    let pollTimer;
    let stopped = false;
    let reconnectDelay = 1000;

    async function connect() {
      if (stopped) return;

      await load();
      if (stopped) return;

      socket = new WebSocket(
        `${WS}?matchId=demo&since=${lastSeq.current}`
      );

      socket.onopen = () => {
        setConnection('Live');
        reconnectDelay = 1000;
      };

      socket.onmessage = event => {
        try {
          const data = JSON.parse(event.data);

          if (data.type === 'chat') {
            if (data.matchId === 'demo' && data.chat) {
              setChat(previous =>
                [data.chat, ...previous].slice(0, 8)
              );
            }
            return;
          }

          // Update commentary when the AI commentary event arrives.
          if (data.type === 'commentary' && data.matchId === 'demo') {
            setBalls(previous =>
              previous.map(item =>
                Number(item.seq) === Number(data.seq)
                  ? { ...item, commentary: data.commentary }
                  : item
              )
            );
            return;
          }

          if (data.type !== 'ball' || data.matchId !== 'demo') return;

          const ball = data.ball || data;
          const seq = Number(data.seq ?? ball.seq);

          if (!seq || seq <= lastSeq.current) return;

          if (lastSeq.current > 0 && seq !== lastSeq.current + 1) {
            load();
            return;
          }

          lastSeq.current = seq;

          const ballInnings = Number(ball.innings);

          if (inningsTracker.current.innings !== ballInnings) {
            inningsTracker.current = {
              innings: ballInnings,
              balls: 0
            };
          }

          inningsTracker.current.balls += 1;
          const legalBalls = inningsTracker.current.balls;

          const ballWithDisplayOver = {
            ...ball,
            displayInnings:
              ball.displayInnings ?? getDisplayInnings(ballInnings),
            displayOver: formatBallOver(legalBalls)
          };

          setScore(previous => ({
            ...previous,
            runs: ball.totalRuns,
            wickets: ball.wickets,
            innings: ball.innings,
            displayInnings:
              ball.displayInnings ?? getDisplayInnings(ball.innings),
            battingTeam:
              ball.innings % 2 === 1 ? 'India' : 'Australia',
            overs: formatOvers(legalBalls),
            legalBalls,
            runRate: legalBalls
              ? Math.round(
                  (ball.totalRuns * 6 / legalBalls) * 100
                ) / 100
              : 0
          }));

          setBalls(previous => {
            if (previous.some(item => Number(item.seq) === seq)) {
              return previous;
            }

            return [ballWithDisplayOver, ...previous].slice(0, 10);
          });
        } catch (error) {
          console.error('Live update error:', error);
          setNotice('Received an invalid live update.');
        }
      };

      socket.onerror = () => setConnection('Connection issue');

      socket.onclose = () => {
        if (stopped) return;

        setConnection('Reconnecting...');
        reconnectTimer = setTimeout(connect, reconnectDelay);
        reconnectDelay = Math.min(reconnectDelay * 2, 10000);
      };
    }

    connect();
    pollTimer = setInterval(load, 10000);

    return () => {
      stopped = true;
      clearTimeout(reconnectTimer);
      clearInterval(pollTimer);
      socket?.close();
    };
  }, []);

  async function auth(kind) {
    try {
      const data = await request(API + '/auth/' + kind, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password, name })
      });

      localStorage.setItem('token', data.token);
      setToken(data.token);
      setNotice('Welcome ' + data.user.name);
      await load();
    } catch (error) {
      setNotice(error.message);
    }
  }

  async function send() {
    if (!msg.trim()) {
      setNotice('Enter a message first.');
      return;
    }

    try {
      await request(API + '/matches/demo/chat', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: 'Bearer ' + token
        },
        body: JSON.stringify({ text: msg })
      });

      setMsg('');
      setNotice('Message posted successfully.');
      await load();
    } catch (error) {
      setNotice(error.message);
    }
  }

  async function ask() {
    if (!question.trim()) {
      setNotice('Enter a question first.');
      return;
    }

    try {
      const data = await request(API + '/matches/demo/ask', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ question })
      });

      setAnswer(data.answer);
    } catch (error) {
      setNotice(error.message);
    }
  }

  async function submitPrediction() {
    if (!token) {
      setPredictionStatus('Please login before submitting a prediction.');
      return;
    }

    try {
      setPredictionLoading(true);
      setPredictionStatus('');

      const latestResponse = await request(
        API + '/matches/demo/balls?since=0'
      );
      const feed = Array.isArray(latestResponse.balls)
        ? latestResponse.balls
        : [];

      let innings = 1;
      let over = 1;

      if (feed.length > 0) {
        const latest = feed[feed.length - 1];

        if (
          latest.wickets >= 10 ||
          (latest.overNumber >= 20 && latest.ballNumber >= 6)
        ) {
          innings = latest.innings + 1;
          over = 1;
        } else {
          innings = latest.innings;
          over = latest.overNumber + 1;
        }
      }

      const data = await request(
        API + '/matches/demo/predictions',
        {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            Authorization: 'Bearer ' + token
          },
          body: JSON.stringify({
            innings,
            over,
            bucket: predictionBucket
          })
        }
      );

      setPredictionStatus(
        `Prediction saved: Innings ${data.innings}, Over ${data.over}, Bucket ${data.bucket}.`
      );

      await load();
    } catch (error) {
      setPredictionStatus(error.message);
    } finally {
      setPredictionLoading(false);
    }
  }

  function logout() {
    localStorage.removeItem('token');
    setToken('');
    setNotice('Logged out.');
    setPredictionStatus('');
  }

  return (
    <main>
      <header>
        <div className="brand">
          <b>KRIK<span>BUZZ</span></b>
          <small>LIVE CRICKET - REAL TIME</small>
        </div>
        <i>● {connection}</i>
      </header>

      <section className="hero">
        <small>INTERNATIONAL FRIENDLY - DEMO MATCH</small>
        <h1>INDIA <em>VS</em> AUSTRALIA</h1>
        <strong>{score.runs}/{score.wickets}</strong>
        <p>
          {score.overs} overs - Innings {score.displayInnings ?? 1}
        </p>
        <div className="flags">India <span>VS</span> Australia</div>
      </section>

      {notice && <p className="notice" role="status">{notice}</p>}

      <div className="grid">
        <section className="card">
          <h2>Ball-by-ball <small>LIVE FEED</small></h2>

          {balls.length === 0 && <p>No balls available yet.</p>}

          {balls.map(ball => {
            const currentScore = `${ball.totalRuns}/${ball.wickets}`;
            const commentary = ball.commentary || '';
            const commentaryHasScore = commentary.includes(currentScore);

            return (
              <div className="ball" key={ball.seq}>
                <b className="ball-over">
                  {ball.displayOver || `${ball.overNumber}.${ball.ballNumber}`}
                </b>

                <span className="ball-divider" aria-hidden="true">|</span>

                <strong className="ball-runs">
                  {ball.wicket ? 'W' : ball.runs === 0 ? '•' : ball.runs}
                </strong>

                <span className="ball-commentary">
                  {commentary || 'Ball completed'}
                </span>

                {!commentaryHasScore && (
                  <small className="ball-score">{currentScore}</small>
                )}
              </div>
            );
          })}
        </section>

        <section className="card">
          <h2>Ask the match</h2>
          <input
            value={question}
            onChange={e => setQuestion(e.target.value)}
            placeholder="Ask about the current match"
            aria-label="Ask a question about the match"
          />
          <button onClick={ask}>Ask assistant</button>
          {answer && <p role="status">{answer}</p>}

          <hr />
          <h2>Fan account</h2>

          {!token ? (
            <>
              <input
                value={name}
                onChange={e => setName(e.target.value)}
                placeholder="Your name"
              />
              <input
                value={email}
                onChange={e => setEmail(e.target.value)}
                placeholder="Email"
              />
              <input
                type="password"
                value={password}
                onChange={e => setPassword(e.target.value)}
                placeholder="Password (6+ characters)"
              />
              <button onClick={() => auth('signup')}>Sign up</button>
              <button className="alt" onClick={() => auth('login')}>Login</button>
            </>
          ) : (
            <>
              <p>You are logged in.</p>
              <button onClick={logout}>Logout</button>
            </>
          )}
        </section>

        <section className="card">
          <h2>Fan chat</h2>

          {chat.length === 0 && <p>No messages yet.</p>}

          {chat.map(message => (
            <p className="chat" key={message.id}>
              <b>{message.username}</b> {message.message}
            </p>
          ))}

          {token ? (
            <div className="send">
              <input
                value={msg}
                onChange={e => setMsg(e.target.value)}
                placeholder="Write a message"
              />
              <button onClick={send}>Send</button>
            </div>
          ) : (
            <p>Login to chat.</p>
          )}
        </section>

        <section className="card">
          <h2>Next Over Prediction</h2>
          <p>Predict the runs scored in the next over.</p>

          <label htmlFor="predictionBucket">Choose a runs bucket</label>
          <select
            id="predictionBucket"
            value={predictionBucket}
            onChange={e => setPredictionBucket(e.target.value)}
          >
            <option value="0-5">0-5 runs</option>
            <option value="6-10">6-10 runs</option>
            <option value="11+">11+ runs</option>
          </select>

          <button
            onClick={submitPrediction}
            disabled={!token || predictionLoading}
          >
            {predictionLoading ? 'Submitting...' : 'Submit Prediction'}
          </button>

          {predictionStatus && (
            <p className="notice" role="status">{predictionStatus}</p>
          )}

          <hr />
          <small>Scoring rules</small>
          <p>Exact bucket: 10 points.</p>
          <p>Adjacent bucket: 3 points.</p>
          <p>Otherwise: 0 points.</p>
        </section>

        <section className="card">
          <h2>Fan leaderboard</h2>

          {leaderboard.length === 0 && <p>No leaderboard entries yet.</p>}

          {leaderboard.map((entry, index) => (
            <p className="chat" key={index}>
              <b>#{index + 1} {entry.user}</b>
              <span> - {entry.points} points</span>
            </p>
          ))}
        </section>
      </div>

      <footer>
        Krikbuzz Live
        <span>Built for cricket fans</span>
      </footer>
    </main>
  );
}
