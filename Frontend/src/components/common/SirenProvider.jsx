import {
  createContext, useCallback, useContext, useEffect, useMemo, useRef, useState,
} from 'react';
import { getAlerts } from '../../services/alertService';
import { getRiskAssessment } from '../../services/riskService';

const SirenContext = createContext(null);
const SILENCED_KEY = 'ig-silenced-siren-signals';

function readSilencedSignals() {
  const stored = localStorage.getItem(SILENCED_KEY);
  if (!stored) return [];
  try {
    const parsed = JSON.parse(stored);
    return Array.isArray(parsed) ? parsed.filter((value) => typeof value === 'string') : [];
  } catch (error) {
    if (!(error instanceof SyntaxError)) throw error;
    localStorage.removeItem(SILENCED_KEY);
    return [];
  }
}

export function SirenProvider({ children }) {
  const [alertIds, setAlertIds] = useState([]);
  const [criticalRisk, setCriticalRisk] = useState(false);
  const [silencedSignals, setSilencedSignals] = useState(readSilencedSignals);
  const [monitorError, setMonitorError] = useState('');
  const [audioUnlocked, setAudioUnlocked] = useState(false);
  const [audioError, setAudioError] = useState('');
  const audioContextRef = useRef(null);
  const audioStateHandlerRef = useRef(null);
  const oscillatorRef = useRef(null);
  const frequencyTimerRef = useRef(null);

  const activeSignals = useMemo(() => [
    ...alertIds.map((id) => `alert:${id}`),
    ...(criticalRisk ? ['critical-risk'] : []),
  ], [alertIds, criticalRisk]);
  const hasUnresolvedSignals = activeSignals.length > 0;
  const sirenActive = activeSignals.some((signal) => !silencedSignals.includes(signal));

  const unlockAudio = useCallback(async () => {
    const AudioContextType = window.AudioContext || window.webkitAudioContext;
    if (!AudioContextType) {
      setAudioError('This browser does not support siren audio.');
      return;
    }
    if (!audioContextRef.current) {
      const context = new AudioContextType();
      const onStateChange = () => setAudioUnlocked(context.state === 'running');
      context.addEventListener('statechange', onStateChange);
      audioContextRef.current = context;
      audioStateHandlerRef.current = onStateChange;
    }
    try {
      await audioContextRef.current.resume();
      const unlocked = audioContextRef.current.state === 'running';
      setAudioUnlocked(unlocked);
      setAudioError(unlocked ? '' : 'Allow audio playback in your browser to hear the siren.');
    } catch {
      setAudioUnlocked(false);
      setAudioError('Allow audio playback in your browser to hear the siren.');
    }
  }, []);

  const stopPlayback = useCallback(() => {
    if (frequencyTimerRef.current) {
      clearInterval(frequencyTimerRef.current);
      frequencyTimerRef.current = null;
    }
    if (oscillatorRef.current) {
      try {
        oscillatorRef.current.stop();
      } catch {
        // The oscillator may already have stopped during cleanup.
      }
      oscillatorRef.current.disconnect();
      oscillatorRef.current = null;
    }
  }, []);

  const startPlayback = useCallback(() => {
    const context = audioContextRef.current;
    if (!context || context.state !== 'running' || oscillatorRef.current) return;
    const oscillator = context.createOscillator();
    const gain = context.createGain();
    oscillator.type = 'triangle';
    oscillator.frequency.value = 660;
    gain.gain.value = 0.1;
    oscillator.connect(gain);
    gain.connect(context.destination);
    oscillator.start();
    oscillatorRef.current = oscillator;
    let highTone = false;
    frequencyTimerRef.current = setInterval(() => {
      if (context.state !== 'running') return;
      oscillator.frequency.setTargetAtTime(highTone ? 660 : 880, context.currentTime, 0.08);
      highTone = !highTone;
    }, 650);
  }, []);

  const refreshSignals = useCallback(async () => {
    const [activeResult, acknowledgedResult, riskResult] = await Promise.allSettled([
      getAlerts({ status: 'active' }),
      getAlerts({ status: 'acknowledged' }),
      getRiskAssessment(),
    ]);
    let errorMessage = '';
    if (activeResult.status !== 'fulfilled' || acknowledgedResult.status !== 'fulfilled') {
      const failed = activeResult.status === 'rejected' ? activeResult.reason : acknowledgedResult.reason;
      errorMessage = failed?.message || 'Live alert monitoring is unavailable.';
    } else {
      const unresolved = [...activeResult.value, ...acknowledgedResult.value]
        .filter((alert) => alert.status !== 'resolved')
        .map((alert) => `alert:${alert.id}`);
      setAlertIds(unresolved.map((signal) => signal.slice('alert:'.length)));
    }

    if (riskResult.status === 'fulfilled') {
      setCriticalRisk(riskResult.value?.state === 'CRITICAL');
    } else if (!errorMessage) {
      errorMessage = riskResult.reason?.message || 'Live risk monitoring is unavailable.';
    }
    setMonitorError(errorMessage);
    if (activeResult.status !== 'fulfilled' || acknowledgedResult.status !== 'fulfilled') {
      return;
    }
  }, []);

  useEffect(() => {
    let active = true;
    const refresh = () => {
      if (active) {
        refreshSignals().catch((error) => {
          if (active) setMonitorError(error.message || 'Live alert monitoring is unavailable.');
        });
      }
    };
    refresh();
    const interval = setInterval(refresh, 3000);
    window.addEventListener('focus', refresh);
    return () => {
      active = false;
      clearInterval(interval);
      window.removeEventListener('focus', refresh);
    };
  }, [refreshSignals]);

  useEffect(() => {
    setSilencedSignals((current) => {
      const active = new Set(activeSignals);
      const next = current.filter((signal) => active.has(signal));
      return next.length === current.length ? current : next;
    });
  }, [activeSignals]);

  useEffect(() => {
    localStorage.setItem(SILENCED_KEY, JSON.stringify(silencedSignals));
  }, [silencedSignals]);

  useEffect(() => {
    const onStorage = (event) => {
      if (event.key === SILENCED_KEY) setSilencedSignals(readSilencedSignals());
    };
    window.addEventListener('storage', onStorage);
    return () => window.removeEventListener('storage', onStorage);
  }, []);

  useEffect(() => {
    const unlock = () => { void unlockAudio(); };
    window.addEventListener('pointerdown', unlock, { once: true });
    window.addEventListener('keydown', unlock, { once: true });
    return () => {
      window.removeEventListener('pointerdown', unlock);
      window.removeEventListener('keydown', unlock);
    };
  }, [unlockAudio]);

  useEffect(() => {
    if (sirenActive && audioUnlocked) startPlayback();
    else stopPlayback();
    return stopPlayback;
  }, [sirenActive, audioUnlocked, startPlayback, stopPlayback]);

  useEffect(() => () => {
    stopPlayback();
    if (audioContextRef.current) {
      if (audioStateHandlerRef.current) {
        audioContextRef.current.removeEventListener('statechange', audioStateHandlerRef.current);
      }
      void audioContextRef.current.close();
    }
  }, [stopPlayback]);

  const stopSiren = useCallback(() => {
    setSilencedSignals((current) => [...new Set([...current, ...activeSignals])]);
  }, [activeSignals]);

  const value = useMemo(() => ({
    hasUnresolvedSignals,
    sirenActive,
    activeSignalCount: activeSignals.length,
    monitorError,
    audioUnlocked,
    audioError,
    enableSirenAudio: unlockAudio,
    stopSiren,
  }), [
    hasUnresolvedSignals, sirenActive, activeSignals.length, monitorError,
    audioUnlocked, audioError, unlockAudio, stopSiren,
  ]);

  return <SirenContext.Provider value={value}>{children}</SirenContext.Provider>;
}

export function useSiren() {
  const context = useContext(SirenContext);
  if (!context) throw new Error('useSiren must be used within SirenProvider.');
  return context;
}
