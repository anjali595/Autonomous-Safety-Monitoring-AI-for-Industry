import { useEffect, useState } from 'react';
import { useOutletContext } from 'react-router-dom';
import { Bell, Check, Plus, Save, Shield, Trash2, UserRound, Siren } from 'lucide-react';
import { getSafetySettings, saveSafetySettings } from '../services/safetySettingsService';

const fieldClass = 'w-full rounded-lg border border-border bg-surface-alt px-3 py-2 text-sm text-text focus:outline-none focus:ring-2 focus:ring-primary/30';
const labelClass = 'mb-1.5 block text-xs font-medium text-text-secondary';

function localId(prefix) {
  return `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
}

function SiteSelect({ value, sites, onChange }) {
  return (
    <select value={value || ''} onChange={onChange} className={fieldClass}>
      <option value="">All sites</option>
      {sites.map((site) => <option key={site.id} value={site.id}>{site.name}</option>)}
    </select>
  );
}

export default function Settings() {
  const { sites = [] } = useOutletContext();
  const [settings, setSettings] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [saved, setSaved] = useState(false);

  const loadSettings = async () => {
    setLoading(true);
    setError('');
    try {
      setSettings(await getSafetySettings());
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadSettings();
  }, []);

  const updateOfficer = (index, key, value) => {
    setSettings((current) => ({
      ...current,
      officers: current.officers.map((officer, itemIndex) => (
        itemIndex === index ? { ...officer, [key]: value } : officer
      )),
    }));
    setSaved(false);
  };

  const updateContact = (index, key, value) => {
    setSettings((current) => ({
      ...current,
      emergencyContacts: current.emergencyContacts.map((contact, itemIndex) => (
        itemIndex === index ? { ...contact, [key]: value } : contact
      )),
    }));
    setSaved(false);
  };

  const addOfficer = () => {
    setSettings((current) => ({
      ...current,
      officers: [...current.officers, {
        id: localId('officer'),
        name: '',
        email: '',
        role: 'Shift Supervisor',
        minimumSeverity: 'critical',
        escalationOrder: current.officers.length + 1,
        siteId: '',
        enabled: true,
        primaryContact: false,
      }],
    }));
    setSaved(false);
  };

  const addContact = () => {
    setSettings((current) => ({
      ...current,
      emergencyContacts: [...current.emergencyContacts, {
        id: localId('contact'),
        name: '',
        category: 'Other',
        phone: '',
        notes: '',
        siteId: '',
        enabled: true,
      }],
    }));
    setSaved(false);
  };

  const handleSave = async () => {
    setSaving(true);
    setError('');
    setSaved(false);
    try {
      const request = {
        emailNotificationsEnabled: settings.emailNotificationsEnabled,
        officers: settings.officers.map(({ id, ...officer }) => ({
          ...officer,
          siteId: officer.siteId || null,
        })),
        emergencyContacts: settings.emergencyContacts.map(({ id, ...contact }) => ({
          ...contact,
          siteId: contact.siteId || null,
        })),
      };
      setSettings(await saveSafetySettings(request));
      setSaved(true);
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return <p role="status" className="text-sm text-text-muted">Loading saved safety settings…</p>;
  }

  if (!settings) {
    return (
      <div className="max-w-3xl space-y-4">
        <p role="alert" className="rounded-xl border border-critical/30 bg-critical/10 p-4 text-sm text-text">
          Could not load saved safety settings: {error}
        </p>
        <button type="button" onClick={loadSettings} className="rounded-lg bg-primary px-4 py-2 text-sm font-medium text-white">
          Retry
        </button>
      </div>
    );
  }

  const primaryIndex = settings.officers.findIndex((officer) => officer.primaryContact);

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <header>
        <h1 className="text-2xl font-bold text-text">Safety Settings</h1>
        <p className="mt-1 text-sm text-text-muted">Persist alert routing, officer hierarchy, and emergency numbers.</p>
      </header>

      {error && (
        <p role="alert" className="rounded-xl border border-critical/30 bg-critical/10 p-3 text-sm text-text">
          {error}
        </p>
      )}

      {primaryIndex >= 0 && (
        <section className="rounded-xl border border-border bg-surface p-5 sm:p-6">
          <div className="mb-5 flex items-center gap-2">
            <UserRound className="h-5 w-5 text-primary" />
            <div>
              <h2 className="font-semibold text-text">Primary Safety Officer</h2>
              <p className="text-xs text-text-muted">Receives warning and critical alerts for the selected site scope.</p>
            </div>
          </div>
          <div className="grid gap-4 md:grid-cols-2">
            {[
              ['name', 'Name', 'text'],
              ['email', 'Alert email', 'email'],
              ['role', 'Role', 'text'],
            ].map(([key, label, type]) => (
              <label key={key} className="block">
                <span className={labelClass}>{label}</span>
                <input
                  type={type}
                  required
                  maxLength={key === 'email' ? 254 : 100}
                  value={settings.officers[primaryIndex][key]}
                  onChange={(event) => updateOfficer(primaryIndex, key, event.target.value)}
                  className={fieldClass}
                />
              </label>
            ))}
            <label className="block">
              <span className={labelClass}>Site scope</span>
              <SiteSelect
                value={settings.officers[primaryIndex].siteId}
                sites={sites}
                onChange={(event) => updateOfficer(primaryIndex, 'siteId', event.target.value)}
              />
            </label>
          </div>
        </section>
      )}

      <section className="rounded-xl border border-border bg-surface p-5 sm:p-6">
        <div className="mb-5 flex items-center gap-2">
          <Bell className="h-5 w-5 text-primary" />
          <div>
            <h2 className="font-semibold text-text">Email Notifications</h2>
            <p className="text-xs text-text-muted">Alerts are emailed after they are safely saved.</p>
          </div>
        </div>
        <label className="flex cursor-pointer items-center justify-between gap-4">
          <span className="text-sm text-text-secondary">Send alert and critical-risk emails to matching officers</span>
          <input
            type="checkbox"
            checked={settings.emailNotificationsEnabled}
            onChange={(event) => {
              setSettings((current) => ({ ...current, emailNotificationsEnabled: event.target.checked }));
              setSaved(false);
            }}
            className="h-4 w-4 accent-primary"
          />
        </label>
        <p className={`mt-4 rounded-lg p-3 text-xs ${
          settings.emailDeliveryConfigured
            ? 'bg-safe-bg text-safe'
            : 'border border-warning/30 bg-warning-bg text-text'
        }`}>
          {settings.emailDeliveryConfigured
            ? 'Email provider is configured.'
              : 'Email delivery needs RESEND_API_KEY and ALERT_EMAIL_FROM in the backend deployment environment before messages can be sent.'}
        </p>
      </section>

      <section className="rounded-xl border border-border bg-surface p-5 sm:p-6">
        <div className="mb-5 flex items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Shield className="h-5 w-5 text-primary" />
            <div>
              <h2 className="font-semibold text-text">Officer Escalation Hierarchy</h2>
              <p className="text-xs text-text-muted">Critical alerts reach all enabled officers; warning alerts go to warning-level recipients.</p>
            </div>
          </div>
          <button type="button" onClick={addOfficer} className="inline-flex items-center gap-1 rounded-lg border border-border px-3 py-2 text-xs font-medium text-text hover:bg-surface-alt">
            <Plus className="h-4 w-4" /> Add officer
          </button>
        </div>
        <div className="space-y-4">
          {settings.officers.map((officer, index) => (
            <article key={officer.id || `officer-${index}`} className="rounded-lg border border-border bg-surface-alt p-4">
              <div className="mb-4 flex items-center justify-between gap-3">
                <p className="text-sm font-semibold text-text">
                  {officer.primaryContact ? 'Primary officer' : `Escalation level ${officer.escalationOrder}`}
                </p>
                {!officer.primaryContact && (
                  <button
                    type="button"
                    onClick={() => {
                      setSettings((current) => ({
                        ...current,
                        officers: current.officers.filter((_, itemIndex) => itemIndex !== index),
                      }));
                      setSaved(false);
                    }}
                    aria-label={`Remove ${officer.name || 'officer'}`}
                    className="rounded-md p-1.5 text-text-muted hover:bg-critical/10 hover:text-critical"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                )}
              </div>
              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
                <label><span className={labelClass}>Name</span><input required maxLength={100} value={officer.name} onChange={(event) => updateOfficer(index, 'name', event.target.value)} className={fieldClass} /></label>
                <label><span className={labelClass}>Email</span><input required type="email" maxLength={254} value={officer.email} onChange={(event) => updateOfficer(index, 'email', event.target.value)} className={fieldClass} /></label>
                <label><span className={labelClass}>Role</span><input required maxLength={80} value={officer.role} onChange={(event) => updateOfficer(index, 'role', event.target.value)} className={fieldClass} /></label>
                <label>
                  <span className={labelClass}>Minimum alert severity</span>
                  <select value={officer.minimumSeverity} onChange={(event) => updateOfficer(index, 'minimumSeverity', event.target.value)} className={fieldClass}>
                    <option value="warning">Warning and critical</option>
                    <option value="critical">Critical only</option>
                  </select>
                </label>
                <label><span className={labelClass}>Escalation order</span><input type="number" min="1" value={officer.escalationOrder} onChange={(event) => updateOfficer(index, 'escalationOrder', Number(event.target.value))} className={fieldClass} /></label>
                <label><span className={labelClass}>Site scope</span><SiteSelect value={officer.siteId} sites={sites} onChange={(event) => updateOfficer(index, 'siteId', event.target.value)} /></label>
                <label className="flex items-center gap-2 text-sm text-text-secondary">
                  <input type="checkbox" checked={officer.enabled} onChange={(event) => updateOfficer(index, 'enabled', event.target.checked)} className="h-4 w-4 accent-primary" />
                  Enabled for notifications
                </label>
              </div>
            </article>
          ))}
        </div>
      </section>

      <section className="rounded-xl border border-border bg-surface p-5 sm:p-6">
        <div className="mb-5 flex items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Siren className="h-5 w-5 text-critical" />
            <div>
              <h2 className="font-semibold text-text">Emergency Contacts</h2>
              <p className="text-xs text-text-muted">India-focused emergency numbers plus editable site-specific contacts.</p>
            </div>
          </div>
          <button type="button" onClick={addContact} className="inline-flex items-center gap-1 rounded-lg border border-border px-3 py-2 text-xs font-medium text-text hover:bg-surface-alt">
            <Plus className="h-4 w-4" /> Add contact
          </button>
        </div>
        <div className="space-y-4">
          {settings.emergencyContacts.map((contact, index) => (
            <article key={contact.id || `contact-${index}`} className="rounded-lg border border-border bg-surface-alt p-4">
              <div className="mb-4 flex items-center justify-between gap-3">
                <div>
                  <h3 className="text-sm font-semibold text-text">{contact.name || 'New emergency contact'}</h3>
                  <a href={`tel:${contact.phone.replace(/[^\d+]/g, '')}`} className="text-sm font-medium text-primary">{contact.phone || 'Add phone number'}</a>
                </div>
                <button
                  type="button"
                  onClick={() => {
                    setSettings((current) => ({
                      ...current,
                      emergencyContacts: current.emergencyContacts.filter((_, itemIndex) => itemIndex !== index),
                    }));
                    setSaved(false);
                  }}
                  aria-label={`Remove ${contact.name || 'emergency contact'}`}
                  className="rounded-md p-1.5 text-text-muted hover:bg-critical/10 hover:text-critical"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </div>
              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
                <label><span className={labelClass}>Contact name</span><input required maxLength={100} value={contact.name} onChange={(event) => updateContact(index, 'name', event.target.value)} className={fieldClass} /></label>
                <label><span className={labelClass}>Category</span><input required maxLength={60} value={contact.category} onChange={(event) => updateContact(index, 'category', event.target.value)} className={fieldClass} /></label>
                <label><span className={labelClass}>Phone number</span><input required type="tel" maxLength={32} value={contact.phone} onChange={(event) => updateContact(index, 'phone', event.target.value)} className={fieldClass} /></label>
                <label><span className={labelClass}>Site scope</span><SiteSelect value={contact.siteId} sites={sites} onChange={(event) => updateContact(index, 'siteId', event.target.value)} /></label>
                <label className="sm:col-span-2"><span className={labelClass}>Notes</span><input maxLength={500} value={contact.notes || ''} onChange={(event) => updateContact(index, 'notes', event.target.value)} className={fieldClass} /></label>
                <label className="flex items-center gap-2 text-sm text-text-secondary">
                  <input type="checkbox" checked={contact.enabled} onChange={(event) => updateContact(index, 'enabled', event.target.checked)} className="h-4 w-4 accent-primary" />
                  Show as available
                </label>
              </div>
            </article>
          ))}
        </div>
        <p className="mt-4 text-xs text-text-muted">
          Confirm local routing for 112 and the availability of 101 fire and 108 ambulance services with local authorities; add your facility’s verified contacts.
        </p>
      </section>

      <div className="flex justify-end">
        <button
          type="button"
          onClick={handleSave}
          disabled={saving}
          className={`inline-flex items-center gap-2 rounded-lg px-5 py-2.5 text-sm font-medium text-white transition-colors disabled:cursor-not-allowed disabled:opacity-50 ${
            saved ? 'bg-safe' : 'bg-primary hover:bg-primary-hover'
          }`}
        >
          {saved ? <><Check className="h-4 w-4" /> Saved</> : <><Save className="h-4 w-4" /> {saving ? 'Saving…' : 'Save Changes'}</>}
        </button>
      </div>
    </div>
  );
}
