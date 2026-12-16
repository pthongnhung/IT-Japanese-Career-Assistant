import {
  AlertTriangleIcon,
  CheckCircleIcon,
  MinusCircleIcon,
  SpinnerIcon,
  XCircleIcon,
} from './Icons.jsx';

const VARIANT_CONFIG = {
  connected: {
    textClass: 'text-[#287052]',
    Icon: CheckCircleIcon,
  },
  loading: {
    textClass: 'text-[#6B9188]',
    Icon: SpinnerIcon,
  },
  warning: {
    textClass: 'text-[#92601D]',
    Icon: AlertTriangleIcon,
  },
  error: {
    textClass: 'text-[#B34F4F]',
    Icon: XCircleIcon,
  },
  nodata: {
    textClass: 'text-[#526763]',
    Icon: MinusCircleIcon,
  },
};

export default function StatusBadge({ state, labels }) {
  const { textClass, Icon } = VARIANT_CONFIG[state] || VARIANT_CONFIG.nodata;
  const label = labels[state] || labels.nodata;

  return (
    <span className={`inline-flex shrink-0 items-center gap-1.5 text-[13px] font-medium ${textClass}`}>
      <Icon className={state === 'loading' ? 'h-4 w-4 animate-spin' : 'h-4 w-4'} />
      <span>{label}</span>
    </span>
  );
}
