import React, { useEffect, useRef, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import AgoraRTC from 'agora-rtc-sdk-ng';
import { dashboardPath, getCurrentUser } from '../utils/auth';
import { errorMessage, getCallToken } from '../services/api';

AgoraRTC.setLogLevel(process.env.NODE_ENV === 'production' ? 3 : 1);

function RemoteVideo({ user }) {
  const ref = useRef(null);
  useEffect(() => {
    if (user.videoTrack && ref.current) user.videoTrack.play(ref.current);
    return () => { user.videoTrack?.stop(); };
  }, [user, user.videoTrack]);
  return <div ref={ref} className="w-full h-full bg-black" />;
}

function VideoCall() {
  const { roomId } = useParams();
  const navigate = useNavigate();
  const me = getCurrentUser();

  const [status, setStatus] = useState('Connecting...');
  const [error, setError] = useState('');
  const [warning, setWarning] = useState('');
  const [joined, setJoined] = useState(false);
  const [info, setInfo] = useState(null);
  const [micOn, setMicOn] = useState(true);
  const [camOn, setCamOn] = useState(true);
  const [remoteUsers, setRemoteUsers] = useState([]);
  const [seconds, setSeconds] = useState(0);

  const clientRef = useRef(null);
  const micRef = useRef(null);
  const camRef = useRef(null);
  const localVideoRef = useRef(null);

  useEffect(() => {
    let cancelled = false;
    const client = AgoraRTC.createClient({ mode: 'rtc', codec: 'vp8' });
    clientRef.current = client;

    const refreshRemote = () => setRemoteUsers([...client.remoteUsers]);

    client.on('user-published', async (user, mediaType) => {
      try {
        await client.subscribe(user, mediaType);
        if (mediaType === 'audio') user.audioTrack?.play();
      } catch { /* subscription can fail if the user left meanwhile */ }
      refreshRemote();
    });
    // Muting audio must not hide the video: just refresh the list from the client's state.
    client.on('user-unpublished', refreshRemote);
    client.on('user-joined', refreshRemote);
    client.on('user-left', refreshRemote);
    client.on('connection-state-change', (cur) => {
      if (cur === 'RECONNECTING') setStatus('Reconnecting...');
      if (cur === 'CONNECTED') setStatus('Connected');
      if (cur === 'DISCONNECTED' && !cancelled) setStatus('Disconnected');
    });
    client.on('token-privilege-will-expire', async () => {
      try {
        const { data } = await getCallToken(roomId);
        await client.renewToken(data.token);
      } catch { /* the session window has ended */ }
    });

    (async () => {
      try {
        setStatus('Checking access...');
        const { data } = await getCallToken(roomId);
        if (cancelled) return;
        setInfo(data);

        setStatus('Joining...');
        await client.join(data.appId, data.channelName, data.token, data.uid);
        if (cancelled) { await client.leave(); return; }

        setStatus('Starting camera and microphone...');
        const problems = [];
        try { micRef.current = await AgoraRTC.createMicrophoneAudioTrack(); } catch { problems.push('microphone'); }
        try { camRef.current = await AgoraRTC.createCameraVideoTrack(); } catch { problems.push('camera'); }
        if (cancelled) return;
        if (problems.length) {
          setWarning(`Could not access your ${problems.join(' and ')}. Check your browser permissions and reload.`);
          if (!camRef.current) setCamOn(false);
          if (!micRef.current) setMicOn(false);
        }
        if (camRef.current && localVideoRef.current) camRef.current.play(localVideoRef.current);
        const tracks = [micRef.current, camRef.current].filter(Boolean);
        if (tracks.length) await client.publish(tracks);

        setJoined(true);
        setStatus('Connected');
      } catch (err) {
        if (cancelled) return;
        setError(err?.response ? errorMessage(err) : 'Could not connect to the call. Check your internet connection and try again.');
        setStatus('Not connected');
      }
    })();

    return () => {
      cancelled = true;
      [micRef.current, camRef.current].forEach(t => { try { t?.stop(); t?.close(); } catch { /* ignore */ } });
      micRef.current = null;
      camRef.current = null;
      client.removeAllListeners();
      client.leave().catch(() => {});
    };
  }, [roomId]);

  useEffect(() => {
    if (!joined) return undefined;
    const t = setInterval(() => setSeconds(s => s + 1), 1000);
    return () => clearInterval(t);
  }, [joined]);

  const toggleMic = async () => {
    if (!micRef.current) return;
    await micRef.current.setEnabled(!micOn);
    setMicOn(!micOn);
  };

  const toggleCam = async () => {
    if (!camRef.current) return;
    await camRef.current.setEnabled(!camOn);
    setCamOn(!camOn);
  };

  const leave = () => navigate(dashboardPath(me?.role), { replace: true });

  const mmss = `${String(Math.floor(seconds / 60)).padStart(2, '0')}:${String(seconds % 60).padStart(2, '0')}`;
  const withVideo = remoteUsers.filter(u => u.hasVideo && u.videoTrack);

  return (
    <div className="min-h-screen bg-[#0a0f1e] text-white flex flex-col">
      <div className="flex justify-between items-center px-6 md:px-8 py-4 bg-slate-900 border-b border-slate-800">
        <div className="flex items-center gap-3">
          <div className="text-xl font-bold text-indigo-400">Dev<span className="text-white">Mentor</span></div>
          {joined && <span className="bg-red-500 text-white text-xs px-2 py-1 rounded-full animate-pulse">● LIVE</span>}
        </div>
        <div className="text-center">
          <div className="text-sm font-semibold">{info?.title || 'Session'}</div>
          {info?.otherParticipant && <div className="text-xs text-slate-400">with {info.otherParticipant}</div>}
        </div>
        <div className="text-right">
          <div className="text-xl font-bold text-green-400 font-mono">{mmss}</div>
          <div className="text-xs text-slate-500">{status}</div>
        </div>
      </div>

      {error && (
        <div className="flex-1 flex items-center justify-center p-8">
          <div className="text-center max-w-md">
            <div className="text-5xl mb-4">📵</div>
            <p className="text-red-400 mb-6">{error}</p>
            <button onClick={leave} className="px-6 py-3 bg-indigo-600 rounded-xl hover:bg-indigo-700 transition font-semibold">Back to dashboard</button>
          </div>
        </div>
      )}

      {!error && (
        <>
          {warning && <div className="bg-yellow-500/15 border-b border-yellow-500/30 px-8 py-3 text-yellow-300 text-sm">{warning}</div>}

          <div className="flex-1 flex flex-col md:flex-row gap-4 p-4 md:p-6">
            <div className="flex-1 bg-slate-800 rounded-2xl overflow-hidden relative min-h-[300px]">
              {withVideo.length === 0 ? (
                <div className="w-full h-full flex items-center justify-center">
                  <div className="text-center">
                    <div className="text-6xl mb-4">👤</div>
                    <p className="text-slate-400 text-lg">
                      {remoteUsers.length > 0 ? `${info?.otherParticipant || 'The other participant'} has their camera off` : `Waiting for ${info?.otherParticipant || 'the other participant'} to join...`}
                    </p>
                  </div>
                </div>
              ) : (
                <div className={`grid h-full gap-2 ${withVideo.length > 1 ? 'grid-cols-2' : 'grid-cols-1'}`}>
                  {withVideo.map(u => <RemoteVideo key={u.uid} user={u} />)}
                </div>
              )}
            </div>

            <div className="md:w-72 h-48 md:h-auto bg-slate-800 rounded-2xl overflow-hidden relative">
              <div ref={localVideoRef} className="w-full h-full" />
              {!camOn && (
                <div className="absolute inset-0 bg-slate-900 flex items-center justify-center">
                  <div className="text-center"><div className="text-4xl mb-2">📷</div><p className="text-slate-400 text-sm">Camera off</p></div>
                </div>
              )}
              <div className="absolute bottom-3 left-3 bg-black/60 px-2 py-1 rounded-lg text-xs">You ({me?.name})</div>
            </div>
          </div>

          <div className="flex justify-center items-center gap-6 py-6 bg-slate-900 border-t border-slate-800">
            <button onClick={toggleMic} disabled={!micRef.current} aria-label={micOn ? 'Mute microphone' : 'Unmute microphone'}
              className={`w-14 h-14 rounded-full flex items-center justify-center text-xl transition disabled:opacity-40 ${micOn ? 'bg-slate-700 hover:bg-slate-600' : 'bg-red-600'}`}>
              {micOn ? '🎤' : '🔇'}
            </button>
            <button onClick={leave} aria-label="Leave call"
              className="w-20 h-20 rounded-full bg-red-600 hover:bg-red-700 flex items-center justify-center text-3xl transition">
              📵
            </button>
            <button onClick={toggleCam} disabled={!camRef.current} aria-label={camOn ? 'Turn camera off' : 'Turn camera on'}
              className={`w-14 h-14 rounded-full flex items-center justify-center text-xl transition disabled:opacity-40 ${camOn ? 'bg-slate-700 hover:bg-slate-600' : 'bg-red-600'}`}>
              {camOn ? '📹' : '🚫'}
            </button>
          </div>
        </>
      )}
    </div>
  );
}

export default VideoCall;
