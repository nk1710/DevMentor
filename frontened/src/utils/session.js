// Session times are stored as local IST date (yyyy-MM-dd) + time (HH:mm).
const IST = '+05:30';
export const JOIN_BEFORE_MIN = 15;
export const JOIN_AFTER_MIN = 30;

export const toDate = (date, time) => new Date(`${date}T${time}:00${IST}`);

export const slotWindow = (slot) => ({ start: toDate(slot.date, slot.startTime), end: toDate(slot.date, slot.endTime) });

export const collegeWindow = (s) => {
    const start = toDate(s.scheduledDate, s.scheduledTime);
    return { start, end: new Date(start.getTime() + (s.durationMinutes || 60) * 60000) };
};

/** 'early' | 'open' | 'ended' */
export const joinState = ({ start, end }, now = new Date()) => {
    if (now < new Date(start.getTime() - JOIN_BEFORE_MIN * 60000)) return 'early';
    if (now > new Date(end.getTime() + JOIN_AFTER_MIN * 60000)) return 'ended';
    return 'open';
};

/** Student refund % if cancelled now (mirrors the backend and the Refund Policy). */
export const studentRefundPercent = (start, now = new Date()) => {
    const hours = (start - now) / 3600000;
    if (hours >= 24) return 100;
    if (hours >= 12) return 50;
    return 0;
};

export const formatDateTime = (date) =>
    date.toLocaleString('en-IN', { timeZone: 'Asia/Kolkata', weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });

export const rupees = (paise) =>
    `₹${((paise || 0) / 100).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;

const BADGE = {
    CONFIRMED: 'bg-green-500/20 text-green-400',
    COMPLETED: 'bg-blue-500/20 text-blue-400',
    CANCELLED: 'bg-red-500/20 text-red-400',
    PENDING: 'bg-yellow-500/20 text-yellow-400'
};
export const badgeClass = (status) =>
    `px-3 py-1 rounded-full text-xs font-medium flex-shrink-0 ${BADGE[status] || BADGE.PENDING}`;
