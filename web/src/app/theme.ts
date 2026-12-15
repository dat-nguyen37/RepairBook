import { createTheme } from '@mui/material/styles';
import { viVN } from '@mui/material/locale';

export const appTheme = createTheme(
  {
    palette: {
      mode: 'light',
      primary: {
        main: '#1565c0',
      },
      secondary: {
        main: '#00897b',
      },
      background: {
        default: '#f5f7fa',
        paper: '#ffffff',
      },
    },
    shape: {
      borderRadius: 8,
    },
    typography: {
      fontFamily: '"Inter", "Roboto", "Segoe UI", "Helvetica Neue", Arial, sans-serif',
      h5: {
        fontWeight: 600,
      },
      h6: {
        fontWeight: 600,
      },
    },
  },
  viVN,
);
