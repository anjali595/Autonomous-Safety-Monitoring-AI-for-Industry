import { useEffect, useState } from 'react';
import { PhoneCall, Siren } from 'lucide-react';
import { useOutletContext } from 'react-router-dom';
import { getSafetySettings } from '../services/safetySettingsService';

export default function EmergencyContacts() {
  const { selectedSite, sites = [] } = useOutletContext();
  const [contacts, setContacts] = useState([]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    getSafetySettings()
      .then((settings) => {
        if (active) setContacts(settings.emergencyContacts.filter((contact) => contact.enabled));
      })
      .catch((requestError) => {
        if (active) setError(requestError.message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => { active = false; };
  }, []);

  const siteName = sites.find((site) => site.id === selectedSite)?.name || selectedSite;
  const availableContacts = contacts.filter((contact) => !contact.siteId || contact.siteId === selectedSite);

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <header>
        <h1 className="text-2xl font-bold text-text">Emergency Contacts</h1>
        <p className="mt-1 text-sm text-text-muted">Quick-dial contacts for {siteName}; verify local service availability.</p>
      </header>
      {loading && <p role="status" className="text-sm text-text-muted">Loading emergency contacts…</p>}
      {error && <p role="alert" className="rounded-xl border border-critical/30 bg-critical/10 p-4 text-sm text-text">Unable to load contacts: {error}</p>}
      {!loading && !error && availableContacts.length === 0 && (
        <p className="rounded-xl border border-border bg-surface p-4 text-sm text-text-muted">
          No enabled emergency contacts are configured for this site. Add verified contacts in Settings.
        </p>
      )}
      {!loading && !error && availableContacts.length > 0 && (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {availableContacts.map((contact) => (
            <article key={contact.id} className="rounded-xl border border-border bg-surface p-5">
              <div className="mb-4 flex items-center gap-2">
                <Siren className="h-5 w-5 text-critical" />
                <span className="text-xs font-semibold uppercase tracking-wide text-text-muted">{contact.category}</span>
              </div>
              <h2 className="text-base font-semibold text-text">{contact.name}</h2>
              {contact.notes && <p className="mt-2 text-sm text-text-muted">{contact.notes}</p>}
              <a
                href={`tel:${contact.phone.replace(/[^\d+]/g, '')}`}
                className="mt-5 inline-flex w-full items-center justify-center gap-2 rounded-lg bg-critical px-4 py-3 text-lg font-bold text-white hover:bg-critical/90"
              >
                <PhoneCall className="h-5 w-5" /> {contact.phone}
              </a>
            </article>
          ))}
        </div>
      )}
      <p className="rounded-xl border border-warning/30 bg-warning-bg p-4 text-xs text-text">
        Emergency numbers are a convenience, not a dispatch service. Confirm local routing and 101/108 availability with authorities, and add your facility’s verified contacts in Settings.
      </p>
    </div>
  );
}
