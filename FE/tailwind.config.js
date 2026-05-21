/** @type {import('tailwindcss').Config} */
import PrimeUI from 'tailwindcss-primeui';

export default {
  darkMode: ['selector', '[class*="app-dark"]'],
  content: ['./index.html', './src/**/*.{vue,js,ts,jsx,tsx}'],
  plugins: [PrimeUI],
  theme: {
    extend: {
      fontSize: {
        xs: ['12px', '16px'],
        sm: ['14px', '20px'],
        base: ['16px', '19.5px'],
        lg: ['18px', '21.94px'],
        xl: ['20px', '24.38px'],
        '2xl': ['24px', '29.26px'],
        '3xl': ['28px', '50px'],
        '4xl': ['48px', '58px'],
        '8xl': ['96px', '106px']
      },
      fontFamily: {
        palanquin: ['Palanquin', 'sans-serif'],
        montserrat: ['Montserrat', 'sans-serif'],
      },
      colors: {
        primary: '#E53E3E',
        'primary-dark': '#C53030',
        'primary-light': '#FC8181',
        'primary-50': '#FEF2F2',
        'primary-100': '#FEE2E2',
        'primary-200': '#FECACA',
        'primary-300': '#FCA5A5',
        'primary-400': '#F87171',
        'primary-500': '#EF4444',
        'primary-600': '#DC2626',
        'primary-700': '#B91C1C',
        'primary-800': '#991B1B',
        'primary-900': '#7F1D1D',
        'coral-red': '#DC2626',
        'slate-gray': '#4B5563',
        'pale-blue': '#F8F9FA',
        'white-400': 'rgba(255, 255, 255, 0.80)'
      },
      boxShadow: {
        '3xl': '0 10px 40px rgba(0, 0, 0, 0.1)'
      },
      backgroundImage: {
        hero: "url('assets/images/collection-background.svg')",
        card: "url('assets/images/thumbnail-background.svg')",
      },
      screens: {
        sm: '576px',
        md: '768px',
        lg: '992px',
        xl: '1200px',
        '2xl': '1920px',
        wide: '1440px'
      },
      animation: {
        'bounce-slow': 'bounce 5s linear infinite',
      }
    }
  }
};
