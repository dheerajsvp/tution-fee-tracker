// A handful of simple line icons, drawn here as inline SVG so the app needs no icon library.
// They are decorative (the words next to them carry the meaning), so they are hidden from screen readers.

function Icon({ className = 'h-5 w-5', children }) {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round"
      aria-hidden="true" className={className}>
      {children}
    </svg>
  )
}

export const DashboardIcon = (props) => (
  <Icon {...props}>
    <rect x="3" y="3" width="7" height="9" rx="1.5" /><rect x="14" y="3" width="7" height="5" rx="1.5" />
    <rect x="14" y="12" width="7" height="9" rx="1.5" /><rect x="3" y="16" width="7" height="5" rx="1.5" />
  </Icon>
)

export const BatchesIcon = (props) => (
  <Icon {...props}>
    <path d="M4 6a2 2 0 0 1 2-2h12v14H6a2 2 0 0 0-2 2z" /><path d="M4 18a2 2 0 0 0 2 2h12" /><path d="M9 8.5h5" />
  </Icon>
)

export const StudentsIcon = (props) => (
  <Icon {...props}>
    <circle cx="9" cy="8" r="3.2" /><path d="M3 20c0-3.3 2.7-6 6-6s6 2.7 6 6" />
    <circle cx="17" cy="9" r="2.4" /><path d="M17 14.2c2.4 0 4 1.8 4 4.3" />
  </Icon>
)

export const GenerateIcon = (props) => (
  <Icon {...props}>
    <rect x="3.5" y="5" width="17" height="15.5" rx="2.5" /><path d="M3.5 10h17M8 3v4M16 3v4M12 13v5M9.5 15.5h5" />
  </Icon>
)

export const ClockIcon = (props) => (
  <Icon {...props}>
    <circle cx="12" cy="12" r="8.5" /><path d="M12 7.5V12l3 2" />
  </Icon>
)

export const ReceiptIcon = (props) => (
  <Icon {...props}>
    <path d="M7 3h10v18l-2.5-1.5L12 21l-2.5-1.5L7 21z" /><path d="M10 8h4M10 12h4" />
  </Icon>
)

export const CheckCircleIcon = (props) => (
  <Icon {...props}>
    <circle cx="12" cy="12" r="8.5" /><path d="m8.5 12.3 2.4 2.4 4.6-5" />
  </Icon>
)

export const InboxIcon = (props) => (
  <Icon {...props}>
    <path d="M4 13l2-7h12l2 7v5a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 18z" /><path d="M4 13h4.5l1 2h5l1-2H20" />
  </Icon>
)

export const WalletIcon = (props) => (
  <Icon {...props}>
    <rect x="3" y="6" width="18" height="13" rx="2.5" /><path d="M3 10h18M16.5 14.5h.01" />
  </Icon>
)
