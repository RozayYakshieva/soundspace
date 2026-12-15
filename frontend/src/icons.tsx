interface IconProps {
    size?: number;
}

function base(size: number) {
    return {
        width: size,
        height: size,
        viewBox: "0 0 24 24",
        fill: "none",
        stroke: "currentColor",
        strokeWidth: 2,
        strokeLinecap: "round" as const,
        strokeLinejoin: "round" as const,
        "aria-hidden": true,
    };
}

export function NoteIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <path d="M9 18V5l12-2v13" />
            <circle cx="6" cy="18" r="3" />
            <circle cx="18" cy="16" r="3" />
        </svg>
    );
}

export function UploadIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
            <path d="M17 8l-5-5-5 5" />
            <path d="M12 3v12" />
        </svg>
    );
}

export function ListIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <path d="M8 6h13M8 12h13M8 18h13" />
            <path d="M3 6h.01M3 12h.01M3 18h.01" />
        </svg>
    );
}

export function SearchIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <circle cx="11" cy="11" r="7" />
            <path d="m21 21-4.3-4.3" />
        </svg>
    );
}

export function PlayIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <polygon points="6 3 20 12 6 21 6 3" />
        </svg>
    );
}

export function EyeIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z" />
            <circle cx="12" cy="12" r="3" />
        </svg>
    );
}

export function EyeOffIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <path d="M9.9 4.24A9.12 9.12 0 0 1 12 4c6.5 0 10 8 10 8a13.16 13.16 0 0 1-1.67 2.68" />
            <path d="M6.61 6.61A13.5 13.5 0 0 0 2 12s3.5 8 10 8a9.74 9.74 0 0 0 5.39-1.61" />
            <path d="M14.12 14.12a3 3 0 1 1-4.24-4.24" />
            <path d="m2 2 20 20" />
        </svg>
    );
}

export function LogoutIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
            <path d="m16 17 5-5-5-5" />
            <path d="M21 12H9" />
        </svg>
    );
}

export function CheckIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <path d="M20 6 9 17l-5-5" />
        </svg>
    );
}

export function AlertIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <path d="M10.29 3.86 1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0Z" />
            <path d="M12 9v4M12 17h.01" />
        </svg>
    );
}

export function InfoIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <circle cx="12" cy="12" r="10" />
            <path d="M12 16v-4M12 8h.01" />
        </svg>
    );
}

export function CloseIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <path d="M18 6 6 18M6 6l12 12" />
        </svg>
    );
}

export function SpinnerIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)} className="spin">
            <path d="M21 12a9 9 0 1 1-6.2-8.56" />
        </svg>
    );
}

export function PauseIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <rect x="6" y="4" width="4" height="16" rx="1" />
            <rect x="14" y="4" width="4" height="16" rx="1" />
        </svg>
    );
}

export function SkipBackIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <polygon points="19 20 9 12 19 4 19 20" />
            <line x1="5" y1="19" x2="5" y2="5" />
        </svg>
    );
}

export function SkipForwardIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <polygon points="5 4 15 12 5 20 5 4" />
            <line x1="19" y1="5" x2="19" y2="19" />
        </svg>
    );
}

export function VolumeIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5" />
            <path d="M15.54 8.46a5 5 0 0 1 0 7.07" />
            <path d="M19.07 4.93a10 10 0 0 1 0 14.14" />
        </svg>
    );
}

export function VolumeMuteIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5" />
            <line x1="23" y1="9" x2="17" y2="15" />
            <line x1="17" y1="9" x2="23" y2="15" />
        </svg>
    );
}

export function TrashIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <path d="M3 6h18" />
            <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6" />
            <path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2" />
            <line x1="10" y1="11" x2="10" y2="17" />
            <line x1="14" y1="11" x2="14" y2="17" />
        </svg>
    );
}

export function MoreIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)} fill="currentColor" stroke="none">
            <circle cx="12" cy="5" r="1.6" />
            <circle cx="12" cy="12" r="1.6" />
            <circle cx="12" cy="19" r="1.6" />
        </svg>
    );
}

export function EditIcon({ size = 20 }: IconProps) {
    return (
        <svg {...base(size)}>
            <path d="M12 20h9" />
            <path d="M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4Z" />
        </svg>
    );
}