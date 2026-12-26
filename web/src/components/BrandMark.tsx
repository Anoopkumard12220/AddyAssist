export function BrandMark({ size = 36 }: { size?: number }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 108 108"
      fill="none"
      aria-label="AddyAssist Logo"
      className="shrink-0"
    >
      <rect width="108" height="108" rx="28" fill="#1B5E63" />
      <path d="M0 64L108 26V108H0V64Z" fill="#14494E" />
      <circle cx="54" cy="54" r="27" stroke="#FFFFFF" strokeOpacity="0.28" strokeWidth="2.6" />
      <path d="M54 33L38 71H45.2L54 48.8L62.8 71H70L54 33Z" fill="#F7F7F5" />
      <circle cx="54" cy="60.5" r="4.2" fill="#8EE0E5" />
    </svg>
  );
}
