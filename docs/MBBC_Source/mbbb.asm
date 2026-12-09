;
	TITLE	"MMBASEBALL PROGRAM for PIC16c622 Processor"
	LIST	p=16c622a, st=ON, mm=ON, r=dec
;
;===============================================================================
;===============================================================================
;===============================================================================
;=========                                                            ==========
;=========                   MMBASEBALL PROGRAM                       ==========
;=========               ( For PIC16C622A Processor )                 ==========
;=========                      mbbb.asm                          ==========
;=========                                                            ==========
;===============================================================================
;===============================================================================
;===============================================================================
;
;MM Baseball/Softball Scoreboard
;Program Specifications
;
;
;Functions:
;
;	Game Clock
;
;		Clock Options		Clock:  0 = h:mm:ss     1 = h:mm 
;					             (5 digits)         (3 digits)
;			Hours = No                      mm:ss                :mm
;			Hours = Yes                   h:mm:ss               h:mm
;
;			For Clock 1, switch to :ss for last minute on clock.
;
;		Clock Reset  (Hrs:Min:Sec)
;
;			Hours = No      0:30:00 / 0:60:00 / 0:90:00
;			Hours = Yes      0:30:00  to 9:30:00 in 30 minute increments
;
;		Flashing Colon when clock is on.
;		Sound game horn when clock times out (3 seconds).
;
;	Home and Guest Scores ( 0 - 19 or 0 - 99 )
;
;	Balls / Strikes / Outs  (Bullets or Numbers, blank zero)
;
;	Inning  ( 0 - 19 )
;
;	Flash Hits and Errors
;
;Hardware:
;
;	Four Scoreboard Transmitter Connectors
;	One remote Clock On/Off Switch
;	No tenth of  a second clock
;	No Shot Timer or Delay of Game Timer
;	No Time of Day Clock
;	No Time Out Timer
;	No battery backup of data.
;	Data is retained for up to 15 minutes after lose of power.
;
;MM Baseball/Softball Scoreboard
;
;
;Program Versions:
; 
;	MBBB	Converted from MBBA		mm/dd/yy
;		 For the PIC Processor
;		     Added:	Clock Reset(Hrs); 0:30:00 - 9:30:00
;				Test Lightbulbs Feature
;				Test Program Feature
;
;       MBBC    Added patch to send data        06/25/01
;               to the Shot Timer Card
;
;KeyBoard Layout:
;
;	Guest Score +10		00
;	Guest Score +1		01
;	Master Reset		02	See notes.
;	Home Score +10		03
;	Home Score +1		04
;
;	Flash Hits		10	Flash hits for 5 seconds.
;	Decrement Min.		11	Game clock must be Off.
;	Clock Reset		12	Game clock must be Off.
;	Clock On/Off		13
;	Decrement Sec.		14	Game clock must be Off.
;	Flash Errors		15	Flash errors for 5 seconds.
;
;	Balls +1		20
;	Strikes +1		21
;	Outs +1			22
;	Innings +1		23
;
;	Remote Clock On/FF	35
;
;	Notes:	New Game:  Press Master Reset then Clock Reset.
;		Test Lights Bulbs:
;			Press Master Reset then Master Reset again.
;			Press Master Reset one more time to reset scoreboard.
;
;Jumper Settings:  ( 1 = Install Junmper)
;
;	J1-A	Score:  0 = (0-19), 1 = (0-99)
;	J1-B	Clock:  0 = h:mm:ss (5 digits),  1 = h:mm (3 digits)
;	J1-C	Hours:  0 = No,  1 = Yes
;	J1-D    N/U
;	J1-E     1 = Test Program
;
;
; Notes:
;
;	Work on Reset System
;
;		Turn GIE off
;
;	Update subroutine index
;
;	Check subroutine levels
;
;	convert Bullet_Decode call to individual decode call
;
;	Define ClockStatus
;
;===============================================================================
;	Hardware Constants
;===============================================================================
;
;	Processor			PIC16C622A
;	Registers			128
;	Stack Levels			8
;
;	Crystal Oscillator		2457600 Hz (2.4576 MHz)
;	Instructions/Sec		614400
;	Instruction Time		1.6276 usec (microseconds)
;
;	TMR0				48 <Interrupt Timer>
;	Timer Interrupt			50 Hz
;	Interrupt Interval		20 msec
;
;	WatchDog Timer			None/Off
;	Power On Delay			10 msec
;
;	Serial Output Baud Rate		2400
;	Bit Time			416.67 usec (microseconds)
;	Instructions/Bit		256
;	Time for 1 Byte (10 bits)	4.1667 msec
;
;===============================================================================
;       Hardware Configuration: Registers and Bit Definitions
;===============================================================================
;
;-------------------------------------------------------------------------------
;       RAM Definition
;-------------------------------------------------------------------------------
;
        __MAXRAM H'BF'
;
;        __BADRAM H'07'-H'09', H'0D'-H'1E', H'87'-H'89', H'8D', H'8F'-H'9E'
;
;-------------------------------------------------------------------------------
;       Configuration Bits
;-------------------------------------------------------------------------------
;
_BODEN_ON	EQU     H'3FFF'		; Brown-out detection enabled/disabled
_BODEN_OFF	EQU     H'3FBF'		; /
_CP_ALL		EQU     H'00CF'		; All memory code protected
_CP_75		EQU     H'15DF'		; Upper 3/4 program memory protected
_CP_50		EQU     H'2AEF'		; Upper 1/2 program memory protected
_CP_OFF		EQU     H'3FFF'		; Code protection off
_PWRTE_OFF	EQU     H'3FFF'		; Power-up timer disabled/enabled
_PWRTE_ON	EQU     H'3FF7'		; /
_WDT_ON		EQU     H'3FFF'		; Watchdog timer enabled/disabled
_WDT_OFF	EQU     H'3FFB'		; /
_LP_OSC		EQU     H'3FFC'		; Low power crystal osc
_XT_OSC		EQU     H'3FFD'		; Crystal/resonator osc
_HS_OSC		EQU     H'3FFE'		; High speed crystal/resonator osc
_RC_OSC		EQU     H'3FFF'		; RC osc
;
	__config	_CP_OFF & _PWRTE_ON & _WDT_OFF & _XT_OSC & _BODEN_ON
;
;	Environment Setup:
;		Resister Variables = 32 Characters
;		Address Labels = 32 Characters
;
;-------------------------------------------------------------------------------
;	Register Definitions
;-------------------------------------------------------------------------------
;
W		EQU     H'0000'
F		EQU     H'0001'
;
;----- Register Files-----------------------------------------------------------
;
;	Page 0  (Bank 0)	       Default
;
INDF		EQU     H'0000'		; -
TMR0		EQU     H'0001'		; -
PCL		EQU     H'0002'		; -
STATUS		EQU     H'0003'		; -
FSR		EQU     H'0004'		; 0
PORTA		EQU     H'0005'		; -
PORTB		EQU     H'0006'		; -
PCLATH		EQU     H'000A'		; 0
INTCON		EQU     H'000B'		; -
PIR1		EQU     H'000C'		; -
CMCON		EQU     H'001F'		; -
;
;	Page 1  (Bank 1)
;
OPTION_REG	EQU     H'0001'		; -
TRISA		EQU     H'0005'		; B'00000000'
TRISB		EQU     H'0006'		; B'01111111'
PIE1		EQU     H'000C'		; -
PCON		EQU     H'000E'		; -
VRCON		EQU     H'001F'		; -
;
;----- STATUS Bits -------------------------------------------------------------
;
IRP		EQU     H'0007'		; 0
RP1		EQU     H'0006'		; 0
RP0		EQU     H'0005'		; 0
NOT_TO		EQU     H'0004'		; 1
NOT_PD		EQU     H'0003'		; 1
Z		EQU     H'0002'		; 1
DC		EQU     H'0001'		; 0
C		EQU     H'0000'		; 0
;
;----- INTCON Bits -------------------------------------------------------------
;
GIE		EQU     H'0007'		; 0
PEIE		EQU     H'0006'		; 0
T0IE		EQU     H'0005'		; 1
INTE		EQU     H'0004'		; 0
RBIE		EQU     H'0003'		; 0
T0IF		EQU     H'0002'		; 0
INTF		EQU     H'0001'		; 0
RBIF		EQU     H'0000'		; 0
;
;----- PIR1 Bits ---------------------------------------------------------------
;
CMIF		EQU     H'0006'		; 0
;
;----- CMCON Bits --------------------------------------------------------------
;
C2OUT		EQU     H'0007'		; 0
C1OUT		EQU     H'0006'		; 0
CIS		EQU     H'0003'		; 0
CM2		EQU     H'0002'		; 1
CM1		EQU     H'0001'		; 1
CM0		EQU     H'0000'		; 1
;
;----- OPTION Bits -------------------------------------------------------------
;
NOT_RBPU	EQU     H'0007'		; 1		OPTION_REG
INTEDG		EQU     H'0006'		; 0
T0CS		EQU     H'0005'		; 0
T0SE		EQU     H'0004'		; 0
PSA		EQU     H'0003'		; 0
PS2		EQU     H'0002'		; 1
PS1		EQU     H'0001'		; 1
PS0		EQU     H'0000'		; 1
;
;----- PIE1 Bits ---------------------------------------------------------------
;
CMIE		EQU     H'0006'		; 0
;
;----- PCON Bits ---------------------------------------------------------------
;
NOT_POR		EQU     H'0001'		; 1
NOT_BOR		EQU     H'0000'		; 1
;
;----- VRCON Bits --------------------------------------------------------------
;
VREN		EQU     H'0007'		; 0
VROE		EQU     H'0006'		; 0
VRR		EQU     H'0005'		; 0
VR3		EQU     H'0003'		; 0
VR2		EQU     H'0002'		; 0
VR1		EQU     H'0001'		; 0
VR0		EQU     H'0000'		; 0
;
;===============================================================================
;	Hardware Variables
;===============================================================================
;
;				 		     Default
;----- PortA				  5 Bits		Hardware Port A
;	
#define	QoutF		PORTA,0 	; 1 Bit(D0)	1	Output Bit
#define	Led2F		PORTA,1 	; 1 Bit(D1)	0	Output Bit
#define	Row0F		PORTA,2		; 1 Bit(D2)	1	Output Bit
#define	Row1F		PORTA,3		; 1 Bit(D3)	1	Output Bit
#define	Row2F		PORTA,4		; 1 Bit(D4)	1	Output Bit
;
;----- PortB				  8 Bits		Hardware Port B
;
#define	PwrOnF		PORTB,0		; 1 Bit(D0)	n/a	Input Bit
#define	Column0F	PORTB,1		; 1 Bit(D1)	n/a	Input Bit
#define	Column1F	PORTB,2		; 1 Bit(D2)	n/a	Input Bit
#define	Column2F	PORTB,3		; 1 Bit(D3)	n/a	Input Bit
#define	Column3F	PORTB,4		; 1 Bit(D4)	n/a	Input Bit
#define	Column4F	PORTB,5		; 1 Bit(D5)	n/a	Input Bit
#define	Column5F	PORTB,6		; 1 Bit(D6)	n/a	Input Bit
#define	JenableF	PORTB,7		; 1 Bit(D7)	1	Output Bit
;
;===============================================================================
;	Game Variables
;===============================================================================
;
;			   	     Default
;
Home01	  equ 32	; 1 Byte	0	Home Score,
Home10	  equ 33	; 1 Byte	0	2 digit BCD data (0-19 or 0-99)
;
Guest01	  equ 34	; 1 Byte	0	Guest Score,
Guest10	  equ 35	; 1 Byte	0	2 digit BCD data (0-19 or 0-99)
;
Balls	  equ 36	; 1 Byte	0	Binary counter (0, 1, 2, 3)
Strikes	  equ 37	; 1 Byte	0	Binary counter (0, 1, 2)
Outs	  equ 38	; 1 Byte	0	Binary counter (0, 1, 2)
;
Inn01	  equ 39	; 1 Byte	0	Innings,
Inn10	  equ 40	; 1 Byte	0	2 digit BCD data (0-99)
;
;===============================================================================
;	Game Clock Variables
;===============================================================================
;
;					     Default
;
ClockTicks 	    equ 43   	   ; 1 Byte	5	Game Clock counter for 1/10 sec
ClockTicksAdj       equ 44	   ; 1 Byte     n       Adj counter for Clock Ticks		
Tenthsec	    equ 45   	   ; 1 Byte	9	Game Clock-1/10 sec (BCD)
Sec01s		    equ 46   	   ; 1 Byte	0	Game Clock-Seconds, Units (BCD)
Sec10s		    equ 47   	   ; 1 Byte	0	Game Clock-Seconds, Tens (BCD)
Min01s		    equ 48   	   ; 1 Byte	0	Game Clock-Minutes, Units (BCD)
Min10s		    equ 49   	   ; 1 Byte	3	Game Clock-Minutes, Tens (BCD)
Hours		    equ 50   	   ; 1 Byte	0	Game Clock-Hours, Units (BCD)
ClockStatus	    equ 51   	   ; 1 Byte	0	Game Clock Change Status
ColonTimer	    equ 52   	   ; 1 Byte	0	Flash Colon Timer
HornTimer	    equ 53   	   ; 1 Byte	0	Horn On Timer
HornDisableTimer    equ 54   	   ; 1 Byte	0	Horn Disable Timer
HornResend	    equ 55   	   ; 1 Byte	0	Horn Resend Timer
;
ClockFlags	    equ 56   	   ; 1 Byte		Clock Flags
#Define ClkOnF      ClockFlags,0   ; 1 Bit(D0)	0	Clock On/Off Flag
#Define BusyMainF   ClockFlags,1   ; 1 Bit(D1)	1	Main Program Busy Flag
#Define ClockNot0F  ClockFlags,2   ; 1 Bit(D2)	1	Game Clock Not=0:00:00
#Define ColonOnF    ClockFlags,3   ; 1 Bit(D3)	1	Display Colon Flag
#Define GameHornF   ClockFlags,4   ; 1 Bit(D4)	0	Auto Game Horn Flag
#Define HornF       ClockFlags,5   ; 1 Bit(D5)	0	Manual Horn Flag
#Define HornOnF     ClockFlags,6   ; 1 Bit(D6)	0	Horn On Flag
;
;===============================================================================
;	System Variables
;===============================================================================
;
;					     Default
;
SysTicks           equ 58	   ; 1 Byte	0	Counter for 1/10 sec interval
SysTimer           equ 59	   ; 1 Byte	0	1/10 sec counter for system refresh
SysTest            equ 60	   ; 1 Byte	0	1/10 sec counter for system test
SysTest1           equ 61	   ; 1 Byte	0	Alternate Counter for system test
;
ResTimer           equ 62	   ; 1 Byte	0	Reset Timer
HitsCounter        equ 63	   ; 1 Byte	0	Flash Hits Counter
HitsAlt            equ 64	   ; 1 Byte	0	Flash Hits Alternator
ErrorsCounter      equ 65	   ; 1 Byte	0	Flash Errors Counter
ErrorsAlt          equ 66	   ; 1 Byte	0	Flash Errors Alternator
;
WorkH              equ 67	   ; 1 Byte	n/a	Temporary Work Variable
WorkL              equ 68	   ; 1 Byte	n/a	Temporary Work Variable
Temp              equ 69	   ; 1 Byte	n/a	Temporary Save for W in Int
IntStatusSave      equ 70	   ; 1 Byte	n/a	Temporary Save for Status in Int
IntFsrSave         equ 71          ; 1 Byte	n/a	Temporary Save for FSR
IntWSave           equ 72          ; 1 Byte	n/a	Temporary Save for W
IntTempSave        equ 73          ; 1 Byte     n/a     Temporary Save for Temp
IntWork            equ 74	   ; 1 Byte	n/a	Temporary Work Variable for Int
IntWorkH           equ 75	   ; 1 Byte	n/a	Temporary Work Variable for Int
IntWorkL           equ 76	   ; 1 Byte	n/a	Temporary Work Variable for Int
IntCount           equ 77          ; 1 Byte	n/a	Temporary Work Variable for Int
;
SystemFlags        equ 78	   ; 1 Byte		System Flags
#Define IntOnF     SystemFlags,0   ; 1 Bit(D0)	0	Software Interrupt On/Off
#Define LampTestF  SystemFlags,1   ; 1 Bit(D1)	0	Lamp Test Flag
#define ResetF     SystemFlags,5   ; 1 Bit(D5)	0	Reset Flag
#Define DimF       SystemFlags,6   ; 1 Bit(D6)	0	Dimmer On/Off Flag
#Define ScoreOnF   SystemFlags,7   ; 1 Bit(D7)	0	Scoreboard On/Off Flag
;
SendFlag01         equ 79	   ; 1 Byte		Send Flags
#Define A00000F    SendFlag01,0	   ; 1 Bit(D0)	n/a
#Define A00001F    SendFlag01,1	   ; 1 Bit(D1)	n/a
#Define A00010F    SendFlag01,2	   ; 1 Bit(D2)	n/a
#Define A00011F    SendFlag01,3	   ; 1 Bit(D3)	n/a
#Define A00100F    SendFlag01,4
#Define A00101F    SendFlag01,5
#Define A00110F    SendFlag01,6
#Define A00111F    SendFlag01,7
;
SendFlag02         equ 80	   ; 1 Byte		Send Flags
#Define A01000F    SendFlag02,0	   ; 1 Bit(D0)	n/a
#Define A01001F    SendFlag02,1	   ; 1 Bit(D1)	n/a
#Define A01010F    SendFlag02,2	   ; 1 Bit(D2)	n/a
#Define A01011F    SendFlag02,3	   ; 1 Bit(D3)	n/a
#Define A01100F    SendFlag02,4	   ; 1 Bit(D4)	n/a
#Define A01101F    SendFlag02,5	   ; 1 Bit(D5)	n/a
#Define A01110F    SendFlag02,6	   ; 1 Bit(D6)	n/a
#Define A01111F    SendFlag02,7	   ; 1 Bit(D7)	n/a
;
;===============================================================================
;	Keyboard Variables
;===============================================================================
;
;------	Key Flag				     Default
;
KeyRow0	           equ 82	; 1 Byte		0
#Define Key00F     KeyRow0,0	; 1 Bit(D0)
#Define Key01F     KeyRow0,1	; 1 Bit(D1)
#Define Key02F     KeyRow0,2	; 1 Bit(D2)
#Define Key03F     KeyRow0,3	; 1 Bit(D3)
#Define Key04F     KeyRow0,4	; 1 Bit(D4)
;
KeyRow1            equ 83	; 1 Byte		0
#Define Key10F     KeyRow1,0	; 1 Bit(D0)
#Define Key11F     KeyRow1,1	; 1 Bit(D1)
#Define Key12F     KeyRow1,2	; 1 Bit(D2)
#Define Key13F     KeyRow1,3	; 1 Bit(D3)
#Define Key14F     KeyRow1,4	; 1 Bit(D4)
#Define Key15F     KeyRow1,5	; 1 Bit(D5)
;
KeyRow2            equ 84	; 1 Byte		0
#Define Key20F     KeyRow2,0	; 1 Bit(D0)
#Define Key21F     KeyRow2,1	; 1 Bit(D1)
#Define Key22F     KeyRow2,2	; 1 Bit(D2)
#Define Key23F     KeyRow2,3	; 1 Bit(D3)
;
KeyRow3            equ 85	; 1 Byte		0
#Define SwitchAF   KeyRow3,0	; 1 Bit(D0)	Jumper(Switch) input A
#Define SwitchBF   KeyRow3,1	; 1 Bit(D1)	Jumper(Switch) input B
#Define SwitchCF   KeyRow3,2	; 1 Bit(D2)	Jumper(Switch) input C
#Define SwitchDF   KeyRow3,3	; 1 Bit(D3)	Jumper(Switch) input D
#Define SwitchEF   KeyRow3,4	; 1 Bit(D4)	Jumper(Switch) input E
;
#Define KeySwF     KeyRow3,5	; 1 Bit(D5)
;
;
;------	Key Timer		 	     Default
;
Key00T	   equ 86	; 1 Byte		n/a
Key01T     equ 87	; 1 Byte		n/a
Key02T     equ 88	; 1 Byte		n/a
Key03T     equ 89	; 1 Byte		n/a
Key04T     equ 90	; 1 Byte		n/a
;
Key10T     equ 91	; 1 Byte		n/a
Key11T     equ 92	; 1 Byte		n/a
Key12T     equ 93	; 1 Byte		n/a
Key13T     equ 94	; 1 Byte		n/a
Key14T     equ 95	; 1 Byte		n/a
Key15T     equ 96	; 1 Byte		n/a
;
Key20T     equ 97	; 1 Byte		n/a
Key21T     equ 98	; 1 Byte		n/a
Key22T     equ 99	; 1 Byte		n/a
Key23T     equ 100	; 1 Byte		n/a
;
KeySwT     equ 101	; 1 Byte		n/a
;
;===============================================================================
;	Serial Data Variables
;===============================================================================
;
;	Format:	(High/Low Control Bits, 5 Bit Address, 9 Bit Data)
;
;	Variable    High Byte	 Low Byte    Description
;	--------    ---------	 --------    --------------------------------------
;	Aaaa00      1aaa00ih	 0gfedcba    i=Bit, hgfe=BCD Data, dcba=BCD Data
;	Aaaa01	    1aaa01ih	 0gfedcba    i=Bit, hgfe=BCD Data, dcba=BCD Data
;	Aaaa10	    1aaa10ih	 0gfedcba    ihgfedcba=Bit Outputs
;	Aaaa11	    1aaa11ih	 0gfedcba    On_Off(i), Dim(h), gfedcba=Bit Outputs
;
;----- Clock Module ------------------------------------------------------------
;
;	5 Digit Clock			     Default
;
A00000H     equ 103		; 1 Byte	n/a	Horn, Sec10s, Sec01s
A00000L     equ 104		; 1 Byte	n/a		"
A00001H     equ 105		; 1 Byte	n/a	Horn, Min10s, Min01s
A00001L     equ 106		; 1 Byte	n/a		"
A00010H     equ 107		; 1 Byte	n/a	Colon(i), Hour1(a-h)
A00010L     equ 108		; 1 Byte	n/a		"
A00011H     equ 109		; 1 Byte	n/a	On_Off(i), Dim(h), N/U(a-g)
A00011L     equ 110		; 1 Byte	n/a		"
;
;	Or 3 Digit Clock
;
;	A00000H/L		2 Bytes		n/a	Horn, Min10s, Min01s
;	A00001H/L		2 Bytes		n/a	Horn, N/U, N/U
;	A00010H/L		2 Bytes		n/a	Colon(i), Hour1(a-h)
;	A00011H/L		2 Bytes		n/a	On_Off(i), Dim(h), N/U(a-g)
;
;----- Score Module ------------------------------------------------------------
;
;	0-19 Score
;
A01000H     equ 111		; 1 Byte	n/a	Home10, Inn01, Home01
A01000L     equ 112		; 1 Byte	n/a		"
A01001H     equ 113		; 1 Byte	n/a	Guest10, Inn10, Guest01
A01001L     equ 114		; 1 Byte	n/a		"
A01010H     equ 115		; 1 Byte	n/a	Hits(i), Errors(h), Outs(fg),
A01010L     equ 116		; 1 Byte	n/a	Strikes(de), Balls(abc)
;
A01011H     equ 117		; 1 Byte	n/a	On_Off(i), Dim(h), N/U(a-g)
A01011L     equ 118		; 1 Byte	n/a		"
;
;	Or 0-99 Score
;
;	A01000H/L		2 Bytes		n/a	Inn10, Home10, Home01
;	A01001H/L		2 Bytes		n/a	Errors, Guest10, Guest01
;	A01010H/L		2 Bytes		n/a	Hits(i), Inn01(abcdefgh)
;	A01011H/L		2 Bytes		n/a	On_Off(i), Dim(h), Outs(fg),
;							Strikes(de), Balls(abc)
;
;----- Misc Module -------------------------------------------------------------
;
A01100H     equ 119		; 1 Byte	n/a	Hits, Strikes, Balls
A01100L     equ 120		; 1 Byte	n/a		"
A01101H     equ 121		; 1 Byte	n/a	Errors, N/U, Outs
A01101L     equ 122		; 1 Byte	n/a		"
A01110H     equ 123		; 1 Byte	n/a	N/U
A01110L     equ 124		; 1 Byte	n/a	"
A01111H     equ 125		; 1 Byte	n/a	On_Off(i), Dim(h), N/U(a-g)
A01111L     equ 126		; 1 Byte	n/a		"
;
;
;	Notes:
;		On_Off(i) always = 'ScoreOnF' for all modules
;		Dim(h) always = 'DimF' for all modules
;
;===============================================================================
;	Main Program Setup
;===============================================================================
;
	org	0
	nop
	nop
	nop
	goto	Start_Pgm
;
;-------------------------------------------------------------------------------
;	Interrupt Vector Entry Point
	org     0x04
	goto	Interrupt_Start
;-------------------------------------------------------------------------------
;
	org 5
;
Segment_Decode:			; Converts a BCD number to 8 Segment Display
;
; Enter with W=Variable to Decode (BCD)
; Uses Temp
; Exit with W=Decoded Value (8 Segments)
;
; Note: This subroutine's code cannot cross a page boundry.
;	Place in page 0 memory.
;
	movwf 	Temp		; Test for valid range 0 to 9
	addlw 	255-9
	btfsc 	STATUS,C
	clrf  	Temp		; set to zero if out of range.
	movf  	Temp,W
	addwf 	PCL,F
;
;	      	Segments	   BCD
;
	retlw 	B'10111111'	  ; 0
	retlw 	B'10000110'	  ; 1
	retlw	B'11011011'	  ; 2
	retlw 	B'11001111'	  ; 3
	retlw 	B'11100110'	  ; 4
	retlw 	B'11101101'	  ; 5
	retlw 	B'11111101'	  ; 6
	retlw 	B'10000111'	  ; 7
	retlw 	B'11111111'	  ; 8
	retlw 	B'11101111'	  ; 9
;
;
Bullet_Decode:	; Converts a BCD number to Bullets
;
; Enter with W = Variable to Decode(BCD)
; Uses Temp
; Exit with W = Bullets
;
; Note:  This subroutine's code cannot cross a page boundry.
;	Place in page 0 memory.
;
	movwf	Temp	; Test for valid range 0 to 4
	addlw	(255-4)
	btfsc	STATUS,C
	clrf	Temp
	movf	Temp,W
	addwf	PCL,F
;		Bullets		BCD
	retlw	B'00000000'	; 0
	retlw	B'00000001'	; 1
	retlw	B'00000011'	; 2
	retlw	B'00000111'	; 3
	retlw	B'00001111'	; 4
;
;Bullet2_Decode:	; Converts a BCD number to 2 Bullets
;
;	movwf	Temp	; Test for valid range 0 to 2
;	addlw	(255-2)
;	btfsc	STATUS,C
;	clrf	Temp
;	goto	Bullet_Dec10
;
;Bullet3_Decode:	; Converts a BCD number to 3 Bullets
;
;	movwf	Temp	; Test for valid range 0 to 3
;	addlw	(255-3)
;	btfsc	STATUS,C
;	clrf	Temp
;	goto	Bullet_Dec10
;
;Bullet4_Decode:	; Converts a BCD number to 4 Bullets
;
; Enter with W = Variable to Decode(BCD)
; Uses Temp
; Exit with W = Bullets
;
; Note:  This subroutine's code cannot cross a page boundry.
;	Place in page 0 memory.
;
;	movwf	Temp	; Test for valid range 0 to 4
;	addlw	(255-4)
;	btfsc	STATUS,C
;	clrf	Temp
;Bullet_Dec10:
;	movf	Temp,W
;	addwf	PCL,F
;		Bullets		BCD
;	retlw	B'00000000'	; 0
;	retlw	B'00000001'	; 1
;	retlw	B'00000011'	; 2
;	retlw	B'00000111'	; 3
;	retlw	B'00001111'	; 4
;	retlw	B'00011111'	; 5
;	retlw	B'00111111'	; 6
;	retlw	B'01111111'	; 7
;	retlw	B'11111111'	; 8
;	retlw	B'00000000'	; 10
;
;
Delay_Msec:
;
;  Delay routine for n milliseconds.
;  Enter with W = number of msec (1 to 256)
;  Uses:  WorkH and WorkL
;
;  Example:
;
;	movlw	100	; Delay approx. 100 msec
;	call Delay_Msec
;
;  Note:  Delay time will be increased by interrupt usage.
;
;
	movwf	WorkH
;
Delay_M10:
	movlw	200
	movwf	WorkL
Delay_M20:
	decfsz	WorkL,F
	goto	Delay_M20
	decfsz	WorkH,F
	goto	Delay_M10
	return
;
;-------------------------------------------------------------------------------
;
	org 256
;
Start_Pgm:
;
;				  Set registers and variables to default values
;
	bsf	STATUS,RP0	; Select page 1 (bank 1)
	movlw	B'10000111'	; Set OPTION register defaults
	movwf	OPTION_REG
	movlw	B'00000000'	; Make PORTA,0 - PORTA,4 outputs
	movwf	TRISA
	movlw	B'01111111'	; Make PORTB,0 - PORTB,6 inputs
	movwf	TRISB		; Make PORTB,7 an output
	bcf	PIE1,CMIE	; Disable comparator interrupt
	bsf	PCON,NOT_POR	; Clear power-on reset flag (note inversion)
	bsf	PCON,NOT_BOR	; Clear brown-out detect flag (note inversion)
	movlw	B'00000000'	; Disable internal voltage reference circuit
	movwf	VRCON
;
	bcf	STATUS,RP0	; Select page 0 (bank 0)
	movlw	0		; Clear W register
	addlw	0		; Set STATUS register bits to known values
;				  C=0, DC=0, Z=1
	movwf	FSR		; Clear File Select Register
	movlw	0
	movwf	PCLATH		; Clear Program Counter High Latch Register
	movlw	B'00100000'
	movwf	INTCON		; Clear and disable interrupt flags
	bcf	PIR1,CMIF	; Clear comparator interrupt
	bcf	CMCON,CIS	; Clear Comparator Input Switch
;				  -connects Vin- of comparator 1 to RA0
	bsf	CMCON,CM0	; Turn comparators off
	bsf	CMCON,CM1
	bsf	CMCON,CM2
;
;
;===============================================================================
; Program Control Logic
;===============================================================================
;
;
ReStart_Pgm:	; Initialize all variables to default values in tables
;
	bsf	JenableF	; Disable configuration jumper read flag
	bcf	QoutF		; Force Serial-Out Lines to logic Low Level
	bcf	Led2F		; Turn Clock-On LED OFF
	bsf	Row0F		; set Row0F=1
	bsf	Row1F		; set Row1F=1
	bsf	Row2F		; set Row2F=1
;
	movlw	32		; Clear RAM locations H20-H7F
	movwf	FSR
;
Start_Pgm10:
;
	clrf	INDF
	incf	FSR,F
	btfss	FSR,7
	goto	Start_Pgm10
;
ClockAdj_Value	equ	15	; Number of sec between 20 msec adj
				; increasing value slows clock
				; decreasing value speeds clock up
;
	movlw	5
	movwf	ClockTicks
	movlw	ClockAdj_Value
	movwf	ClockTicksAdj
	movlw	9
	movwf	Tenthsec
	movlw	3		; Set Minute 10's to 3
	movwf	Min10s
	movlw	B'00001110'	; Set clock to OFF
	movwf	ClockFlags	; Set BusyMainF=1
;				  Set ClockNot0F=1
	bcf	ColonOnF	; Set ColonOnF=0
;				  Set GameHornF=0
;				  Set HornF=0
	bcf	JenableF	; Set JenableF = 0	Select Switch Inputs
;
;	Set switch variables
;
	btfss	Column0F	; If Column0F = 0 then Set SwitchAF = 1
	bsf	SwitchAF
	btfss	Column1F	; If Column1F = 0 then Set SwitchBF = 1
	bsf	SwitchBF
	btfss	Column2F	; If Column2F = 0 then Set SwitchCF = 1
	bsf	SwitchCF
	btfss	Column3F	; If Column3F = 0 then Set SwitchDF = 1
	bsf	SwitchDF
	btfss	Column4F	; If Column4F = 0 then Set SwitchEF = 1
	bsf	SwitchEF
;
	bsf	JenableF	; Set JenableF = 1
;
	Call Clock_Module
	Call Score_Module
	Call Misc_Module
	Call Score_On
;
; Turn interrupts on.  Hardware Timer Interrupt Set for 50HZ
;
TMR0_Value	equ	256-(48-0)	; 50Hz Interrupt Timer
;
	movlw	TMR0_Value
	movwF	TMR0
;
	bsf	INTCON,GIE
;
	bsf IntOnF		; Turn interrupts on. (software)
;
	movlw	250		; 250 msec delay
	call	Delay_Msec
	movlw	250		; 250 msec delay
	call	Delay_Msec
	movlw	250		; 250 msec delay
	call	Delay_Msec
	movlw	250		; 250 msec delay
	call	Delay_Msec
;
	Call Send_All		; resend all data
	clrf KeyRow0		; clear key flags
	clrf KeyRow1
	clrf KeyRow2
	clrf KeyRow3
	bcf BusyMainF		; Set BusyMainF = 0
	goto Main_Program_Loop
;
;===============================================================================
;	Main Program
;===============================================================================
;
Main_Program_Loop:
;
;
Main_Loop10:	  
;
	goto Key_Input		; Process Key Input
;
Main_Loop20:
;
	goto System_Check	; System check routine
;
Main_Loop30:
;
	goto System_Test	; System Test Routine
;
Main_Loop40:	  
;
	goto Power_Check	; Check for loss of power
;
Main_Loop50:
;
	goto Main_Program_Loop
;
;-------------------------------------------------------------------------------
;
Key_Input:			; Process Key Input
;
Key_00:				; Guest Score +10
;
	btfss Key00F		; If Key00F=0 then Go To Key_01
	goto Key_01
	bcf Key00F		; Key00F=0
;
Key_00A:
;
	incf Guest10,F		; Inc Guest10
	movf Guest10,W		; If Guest10 > 9 then Go To Key_00B (ck for over 99)
	addlw 255-9
	btfsc STATUS,C
	goto Key_00B
	btfsc SwitchAF		; If SwitchAF =1 then Go To Key_00C (ck for over 19)
	goto Key_00C
	addlw 9-1		; If  Guest10 < 2 then Go To Key_00C
	btfss STATUS,C
	goto Key_00C
;
Key_00B:
;
	clrf Guest10		; Guest10 = 0
;	clrf Guest01		; Guest01 = 0
;
Key_00C:
;
	call Score_Module
;
;-------------------------------------------------------------------------------
;
Key_01:				; Guest Score +1
;
	btfss	Key01F		; If Key01F=0 then Go To Key_02
	goto	Key_02
	bcf	Key01F		; Key01F=0
	incf	Guest01,F	; Inc Guest01
	movlw	256-10		; If Guest01 <10 then Go To Key_00C, units rolled?
	addwf	Guest01,W
	btfss	STATUS,C
	goto	Key_00C
	clrf	Guest01		; Guest01 = 0
	goto	Key_00A		; Go To Key_00A
;
;-------------------------------------------------------------------------------
;
Key_02:				; Master Reset
;
	btfss	Key02F		; If Key02F=0 then Go To Key_03
	goto	Key_03
	bcf	Key02F		; Key02F=0
	bsf	BusyMainF	; Set BusyMainF = 1, Disable clock on/off
	btfsc	ClkOnF		; If 'ClkOnF' = 1 Then Go To Key_02A
	goto	Key_02A		; Game clock must be Off
	movlw	20		; Set ResTimer =  20, 2 Seconds
	movwf	ResTimer
;
M_Reset05:			; Wait up to 2 seconds for second key
;
	clrw			; If ResTimer = 0 Then Go To M_Reset99
	addwf	ResTimer,W	; Timed out?
	btfsc	STATUS,Z
	goto	M_Reset99
	btfsc	Key12F		; If Key12F = 1 Then Go To M_Reset10
	goto	M_Reset10	; Reset system?
	btfsc	Key02F		; If Key02F = 1 Then Go To M_Reset50
	goto	M_Reset50	; Test lightbulbs?
	goto	M_Reset05	; Do loop again and check again for second key press
;
M_Reset10:			; Master Reset + Clock Reset  =  Reset System
;
	bsf	ResetF		; Set ResetF = 1
	goto	ReStart_Pgm	; Go To ReStart_Pgm to Reset System, No Return From Here!
;
M_Reset50:			; Master Reset + Master Reset  = Test Lightbulbs
;
	bcf	Key02F
	call	Lamp_Test	; Call Lamp_Test routine
;
M_Reset55:
	btfss	Key02F		; wait for reset again
	goto	M_Reset55
	goto	M_Reset10	; reset system
;
M_Reset99:
;
	bcf	Key02F		; Key02F=0
	bcf	Key12F		; Key12F=0
	clrf	ResTimer	; Set ResTimer = 0
;
Key_02A:
;
	bcf	BusyMainF	; Set BusyMainF = 0 to enable clock on/off
;
;-------------------------------------------------------------------------------
;
Key_03:				; Home Score +10
;
	btfss	Key03F		; If Key03F=0 then Go To Key_04
	goto	Key_04
	bcf	Key03F		; Key03F=0
;
Key_03A:
;
	incf	Home10,F	; Inc Home10
	movf	Home10,W	; If Home10 > 9 then Go To Key_03B (ck for over 99)
	addlw	255-9
	btfsc	STATUS,C
	goto	Key_03B
	btfsc	SwitchAF	; If SwitchAF = 1 then Go To Key_03C(ck for over 19)
	goto	Key_03C
	addlw	9-1		; If Home10 < 2 then Go To Key_03C
	btfss	STATUS,C
	goto	Key_03C
;
Key_03B:
;
	clrf	Home10		; Home10 = 0
;	clrf	Home01		; Home01 = 0
;
Key_03C:
;
	call	Score_Module	; Call Score_Module Routine
;
;-------------------------------------------------------------------------------
;
Key_04:				; Home Score +1
;
	btfss	Key04F		; If Key04F=0 then Go To Key_10
	goto	Key_10
	bcf	Key04F		; Key04F=0
	incf	Home01,F	; Inc Home01
	movf	Home01,W	; If Home01 < 10 then Go To Key_03C (units rolled?)
	addlw	255-9
	btfss	STATUS,C
	goto	Key_03C
	clrf	Home01		; Home01 = 0
	goto	Key_03A		; Go To Key_03A (increment ten's)
;
;-------------------------------------------------------------------------------
;
Key_10:				; Flash Hits
;
	btfss	Key10F		; If Key10F=0 then GO To Key_11
	goto	Key_11
	bcf	Key10F		; Key10F=0
	movlw	8		; Set HitsCounter = 8 (turn hits counter on)
	movwf	HitsCounter
;
;-------------------------------------------------------------------------------
;
Key_11:				; Decrement Min
;
	btfss	Key11F		; If Key11F= 0 then Go To Key_12
	goto	Key_12
	bcf	Key11F		; Key11F=0
	bsf	BusyMainF	; Set BusyMainF= 1 (Disable clock on/off)
	btfsc	ClkOnF		; If 'ClkOnF' = 1 then Go To Key_11A (Game clock must be Off)
	goto	Key_11A
	call	Dec_Min		; Call Dec_Min
	call	Clk_Cleanup	; Call Clk_Cleanup
	call	Clock_Module	; Call Clock_Module
;
Key_11A:
;
	bcf	BusyMainF		; Set BusyMainF = 0 (enable clock on/off)
;
;-------------------------------------------------------------------------------
;
Key_12:				; Clock Reset
;
	btfss	Key12F		; If Key12F= 0 then Go To Key_13
	goto	Key_13
	bcf	Key12F		; Key12F=0
	bsf	BusyMainF	; Set BusyMainF = 1 (Disable clock on/off)
	btfsc	ClkOnF		; If 'ClkOnF' = 1 then Go To Key_12A (Game clock must be Off)
	goto	Key_12A
	call	Clock_Reset	; Call Clock_Reset
	call	Clock_Module	; Call Clock_Module
;
Key_12A:
;
	bcf	BusyMainF	; Set BusyMainF = 0 (enable clock on/off)
;
;-------------------------------------------------------------------------------
;
Key_13:				; Clock On/Off
;
	btfss	Key13F		; If Key13F= 0 then Go To Key_14
	goto	Key_14
	bcf	Key13F		; Key13F=0 (No Action, Handled in Interrupt)
;
;-------------------------------------------------------------------------------
;
Key_14:				; Decrement Sec
;
	btfss	Key14F		; If Key14F= 0 then Go To Key_15
	goto	Key_15
	bcf	Key14F		; Key14F=0
	bsf	BusyMainF	; Set BusyMainF = 1 (Disable clock on/off)
	btfsc	ClkOnF		; If 'ClkOnF' = 1 then Go To Key_14A (Game clock must be Off)
	goto	Key_14A
	call	Dec_Sec		; Call Dec_Sec
	call	Clk_Cleanup	; Call Clk_Cleanup
	call	Clock_Module	; Call Clock_Module
;
Key_14A:
;
	bcf	BusyMainF	; Set BusyMainF = 0 (enable clock on/off)
;
;-------------------------------------------------------------------------------
;
Key_15:				; Flash Errors
;
	btfss	Key15F		; If Key15F = 0 then Go To Key_20
	goto	Key_20
	bcf	Key15F		; Key15F=0
	movlw	8		; Set ErrorsCounter = 8 (turn errors counter on)
	movwf	ErrorsCounter
;
;-------------------------------------------------------------------------------
;
Key_20:				; Balls +1
;
	btfss	Key20F		; If Key20F = 0 then GO To Key_21
	goto	Key_21
	bcf	Key20F		; Key20F=0
	incf	Balls,F		; Inc Balls
	movf	Balls,W		; If Balls > 3 then Balls = 0
	addlw	255-3
	btfsc	STATUS,C
	clrf	Balls
	call	Score_Module	; Call Score_Module
	call	Misc_Module	; Call Misc_Module
;
;-------------------------------------------------------------------------------
;
Key_21:				; Strikes +1
;
	btfss	Key21F		; If Key21F = 0 then Go To Key_22
	goto	Key_22
	bcf	Key21F		; Key21F=0
	incf	Strikes,F	; Inc Strikes
	movf	Strikes,W	; If Strikes > 2 then Strikes = 0
	addlw	255-2
	btfsc	STATUS,C
	clrf	Strikes
	call	Score_Module	; Call Score_Module
	call	Misc_Module	; Call Misc_Module
;
;-------------------------------------------------------------------------------
;
Key_22:				; Outs +1
;
	btfss	Key22F		; If Key22F = 0 then Go To Key_23
	goto	Key_23
	bcf	Key22F		; Key22F=0
	incf	Outs,F		; Inc Outs
	movf	Outs,W		; If Outs > 2 then Outs = 0
	addlw	255-2
	btfsc	STATUS,C
	clrf	Outs
	call	Score_Module	; Call Score_Module
	call	Misc_Module	; Call Misc_Module
;
;-------------------------------------------------------------------------------
;
Key_23:				; Innings +1
;
	btfss	Key23F		; If Key23F = 0 then Go To KeySw
	goto	KeySw
	bcf	Key23F		; Key23F=0
	incf	Inn01,F		; Inc Inn01
	movf	Inn01,W		; If Inn01 < 10 then Go To Key_23B
	addlw	255-9
	btfss	STATUS,C
	goto	Key_23B
	clrf	Inn01		; Inn01 = 0
	incf	Inn10,F		; Inc Inn10
	movf	Inn10,W		; If  Inn10 < 2 then Go To Key_23B (ck for > 19 ?)
	addlw	255-1
	btfss	STATUS,C
	goto	Key_23B
	clrf	Inn10		; Inn10 = 0
;
Key_23B:
;
	call	Score_Module	; Call Score_Module
	call	Misc_Module	; Call Misc_Module
;
;-------------------------------------------------------------------------------
;
KeySw:				; Clock On/Off
;
	btfss	KeySwF		; If KeySwF= 0 then Go To KeySwA
	goto	KeySwA
	bcf	KeySwF		; KeySwF=0 (No Action, Handled in Interrupt)
;
KeySwA:
;
	goto	Main_Loop20	; Go to Main_Loop20
;
;-------------------------------------------------------------------------------
;
System_Check:			; System check routine
;
	movf	SysTimer,W	; If 'SysTimer' <> 0 then Go To Sys_Chk05
	addlw	0		; Resend all data every 3 sec.
	btfss	STATUS,Z
	goto	Sys_Chk05
	movlw	30		; Set 'SysTimer' =  30 (3 Seconds)
	movwf	SysTimer
	call	Send_All	; Call 'Send_All'
;
Sys_Chk05:			; Resend Horn Off
;
	movf	HornTimer,W	; If HornTimer <> 0 then Go To Sys_Chk10
	addlw	0
	btfss	STATUS,Z
	goto	Sys_Chk10
	movf	HornDisableTimer,W	; If HornDisableTimer = 0 then Go To Sys_Chk10
	addlw	0
	btfsc	STATUS,Z
	goto	Sys_Chk10
	movf	HornResend,W	; If HornResend <> 0 then Go To Sys_Chk10
	addlw	0
	btfss	STATUS,Z
	goto	Sys_Chk10
;
	movlw	2		; Set 'HornResend' = 2 (0.2 Seconds)
	movwf	HornResend
	bsf	A00000F		; Set A00000F = 1 (Resend Horn Off Data)
	bsf	A00001F		; Set A00001F = 1
;
Sys_Chk10:			; Flash Hits
;
	movf	HitsCounter,W	; If HitsCounter = 0 then Go To Sys_Chk20
	addlw	0
	btfsc	STATUS,Z
	goto	Sys_Chk20
	movf	HitsAlt,W	; If HitsAlt <> 0 then Go To Sys_Chk20
	addlw	0
	btfss	STATUS,Z
	goto	Sys_Chk20
	decf	HitsCounter,F	; Dec HitsCounter
	movf	HitsCounter,W	; If HitsCounter = 0 Then Go To Sys_Chk13
	addlw	0		; Flash Hits for Count
	btfsc	STATUS,Z
	goto	Sys_Chk13
;
	movlw	6		; Set HitsAlt =  6 (0.6 Seconds)
	movwf	HitsAlt
	btfsc	A01100H,1	; If A01100H(D1) = 1 then Go To Sys_Chk13
	goto	Sys_Chk13	; Count <> 0, toggle
	bsf	A01010H,1	; Set A01010H(D1) = 1
	bsf	A01100H,1	; Set A01100H(D1) = 1
	goto	Sys_Chk15	; Go To Sys_Chk15
;
Sys_Chk13:
;
	bcf	A01010H,1	; Set A01010H(D1) = 0 (turn off)
	bcf	A01100H,1	; Set A01100H(D1) = 0
;
Sys_Chk15:
;
	bsf	A01010F		; Set A01010F = 1	(Send Hits data)
	bsf	A01100F		; Set A01100F = 1
;
Sys_Chk20:				; Flash Errors
;
	movf	ErrorsCounter,W		; If ErrorsCounter = 0 then Go To Sys_Chk40
	addlw	0
	btfsc	STATUS,Z
	goto	Sys_Chk40
	movf	ErrorsAlt,W		; If ErrorsAlt <> 0 then Go To Sys_Chk40
	addlw	0
	btfss	STATUS,Z
	goto	Sys_Chk40
	decf	ErrorsCounter,F		; Dec ErrorsCounter
	movf	ErrorsCounter,W		; If ErrorsCounter = 0 then Go To Sys_Chk30
	addlw	0			; Flash Errors
	btfsc	STATUS,Z
	goto	Sys_Chk30
;
	movlw	6		; Set ErrorsAlt = 6 (0.6 Seconds)
	movwf	ErrorsAlt
	btfsc	A01101H,1	; If A01101H(D1) = 1 then Go To Sys_Chk30
	goto	Sys_Chk30	; Counter <> 0, toggle
	bsf	A01101H,1	; Set A01101H(D1) =  1
	btfss	SwitchAF	; If SwitchAF = 0 then Go To Sys_Chk25
	goto	Sys_Chk25
	bsf	A01001H,1	; Set A01001H(D1) = 1
	goto	Sys_Chk35	; Go To Sys_Chk35
;
Sys_Chk25:
;
	bsf	A01010H,0	; Set A01010H(D0) = 1
	goto	Sys_Chk35	; Go To Sys_Chk35
;
Sys_Chk30:
;
	bcf	A01101H,1	; Set A01101H(D1) = 0 (Counter = 0, turn off)
	btfss	SwitchAF	; If SwitchAF = 0 then Go To Sys_Chk33
	goto	Sys_Chk33	; chk module setup
	bcf	A01001H,1	; Set A01001H(D1) = 0
	goto	Sys_Chk35	; Go To Sys_Chk35
;
Sys_Chk33:
;
	bcf	A01010H,0	; Set A01010H(D0) =  0
;
Sys_Chk35:
;
	bsf	A01101F		; Set A01101F = 1
	btfss	SwitchAF	; If SwitchAF = 0 then Go To Sys_Chk37
	goto	Sys_Chk37	; chk module setup
	bsf	A01001F		; Set A01001F = 1
	goto	Sys_Chk40	; Go To Sys_Chk40
;
Sys_Chk37:
;
	bsf	A01010F		; Set A01010F = 1
;
Sys_Chk40:
;
	goto	Main_Loop30	; Go to Main_Loop30
;
;-------------------------------------------------------------------------------
;
System_Test:			; System Test Routine
;
	btfss	SwitchEF	; If SwitchEF = 0 then Go To Sys_Test50
	goto	Sys_Test50
	movf	SysTest,W	; If SysTest <> 0 then Go To Sys_Test50
	addlw	0
	btfss	STATUS,Z
	goto	Sys_Test50
	movlw	10		; Set 'SysTest' = 10
	movwf	SysTest		; Every 1.0 sec, Increment all game variables
	bsf	Key01F		; Set 'Key01F' = 1 (Guest Score + 1)
	bsf	Key04F		; Set 'Key04F' = 1 (Home Score + 1)
	bsf	Key20F		; Set 'Key20F' = 1 (Balls + 1)
	bsf	Key21F		; Set 'Key21F' = 1 (Strikes + 1)
	bsf	Key22F		; Set 'Key22F' = 1 (Outs + 1)
	bsf	Key23F		; Set 'Key23F' = 1 (Innings + 1)
	movf	SysTest1,W	; If 'SysTest1' <> 0 Then Go To Sys_Test40
	addlw	0
	btfss	STATUS,Z
	goto	Sys_Test40
	movlw	10		; SysTest1 = 10 (10.0 Seconds)
	movwf	SysTest1
	bsf	Key10F		; Set 'Key10F' = 1 (Flash Hits)
	bsf	Key15F		; Set 'Key15F' = 1 (Flash Errors)
	goto	Sys_Test50	; Go To Sys_Test50
;
Sys_Test40:
;
	decf	SysTest1,F	; Dec SysTest1
;
Sys_Test50:
;
	goto	Main_Loop40	; Go to Main_Loop40
;
;-------------------------------------------------------------------------------
;
Power_Check:			; Check Loss of Power
;
	btfsc	PwrOnF		; If PwrOnF = 1 then Go To Pwr_Chk_End
	goto	Pwr_Chk_End
	bcf	IntOnF		; Set IntOnF = 0 (Power off, disable interrupts)
	bcf	ClkOnF		; Set ClkOnF = 0 (Turn clock off)
	bcf	Led2F		; Set Led2F = 0 (Turn clock LED off)
;
;
Pwr_Chk01:
	movlw	250		; 250 msec delay
	call	Delay_Msec
;
	btfsc	JenableF	; If  JenableF = 1 then Go To Pwr_Chk15
	goto	Pwr_Chk15	; Toggle Jenable as long as power is off.
	bsf	JenableF	; Set JenableF = 1
	goto	Pwr_Chk17	; Go To Pwr_Chk17
;
Pwr_Chk15:
;
	bcf	JenableF	; Set JenableF = 0
;
Pwr_Chk17:
;
	btfss	PwrOnF		; If PwrOnF = 0 then Go To Pwr_Chk01
	goto	Pwr_Chk01
	bsf	JenableF	; Set JenableF = 1
	bsf	IntOnF		; Set IntOnF = 1 (Power restored, endable interrrupts)
	movlw	2		; Set SysTimer = 2 (Reset System Check Timer)
	movwf	SysTimer
;
Pwr_Chk_End:
;
	goto	Main_Loop50	; Go to Main_Loop50
;
;===============================================================================
;
Interrupt_Start:		; Save W, STATUS. FSR and Reset the timer
;
	movwf	IntWSave		; Copy W to TEMP register
	swapf	STATUS,W	; Swap STATUS to be saved into W
	movwf	IntStatusSave	; Save STATUS to bank zero IntStatusSave
	movf	FSR,W		; Temp save FSR
	movwf	IntFsrSave
	movf	Temp,W
	movwf	IntTempSave	; Save Temp in IntTempSave
;
	movlw	TMR0_Value	; Reset Hardware Interrupt Timer
	movwf	TMR0
	bcf	INTCON,T0IF
	btfss	IntOnF		; If IntOnF=0 then Go To Interrupt_End
	goto	Interrupt_End	; Exit Interrupt
;
;
Interrupt_10:	goto	General_Timers		; General Purpose Timers
;
Interrupt_20:	goto	Keyboard_Scan		; Keyboard Scan Routine
;
Interrupt_30:	goto	Clock_OnOff		; Process Clock On/Off Keys
;
Interrupt_40:	goto	Game_Clock		; Game Clock Routine
;
Interrupt_50:	goto	Horn_Processing		; Process Horn On/Off
;
Interrupt_60:	goto	Send_Serial_Data	; Send Serial Data Routine
;
Interrupt_90:
;
Interrupt_End:		; Restore W, STATUS and FSR
;
	movf	IntTempSave,W	; Restore Temp
	movwf	Temp
	movf	IntFsrSave,W	; Restore FSR
	movwf	FSR
	swapf	IntStatusSave,W	; Swap IntStatusSave into W
;				  Sets bank to original state
	movwf	STATUS		; Move W into STATUS
	swapf	IntWSave,F	; Swap WTemp
	swapf	IntWSave,W	; Swap WTemp into W
;
	retfie			; Return From Interrupt, enable GIE
;
;
;
General_Timers:	; General Purpose Timers
;
	movf	SysTicks,F	; If SysTicks = 0 then Go To Int_020 Master ticks for .1sec.
	btfsc	STATUS,Z
	goto	Int_020
	decfsz	SysTicks,F	; Dec SysTicks
	goto	Int_100		; If SysTick <> 0 the Go To Int_100
Int_020:
	movlw	5		; Set SysTicks = 5, 1/10 sec. interval
	movwf	SysTicks
	movf	SysTimer,F	; If 'SysTimer' not = 0 then Dec 'SysTimer,  1/10 sec timers
	btfss	STATUS,Z
	decf	SysTimer,F
	movf	SysTest,F	; If 'SysTest' not = 0 then Dec 'SysTest'
	btfss	STATUS,Z
	decf	SysTest,F
;
	movf	HornTimer,F	; If HornTimer = 0 then Go To Int_050	Horn timers
	btfsc	STATUS,Z
	goto	Int_050
	decf	HornTimer,F	; Dec HornTimer
	movf	HornTimer,F	; If HornTimer <> 0 then Go To Int_050
	btfss	STATUS,Z
	goto	Int_050
	movlw	30		; Set 'HornDisableTimer' = 30,  3 Seconds
	movwf	HornDisableTimer
Int_050:
	movf	HornDisableTimer,F	; If 'HornDisableTimer' not = 0
	btfss	STATUS,Z		; then Dec 'HornDisableTimer'
	decf	HornDisableTimer,F
	movf	HornResend,F		; If 'HornResend' not = 0 then Dec 'HornResend'
	btfss	STATUS,Z
	decf	HornResend,F
Int_060:
	movf	HitsAlt,F
	btfss	STATUS,Z
	decf	HitsAlt,F
	movf	ErrorsAlt,F
	btfss	STATUS,Z
	decf	ErrorsAlt,F
	movf	ResTimer,F
	btfss	STATUS,Z
	decf	ResTimer,F
;
Int_100:
;
	goto	Interrupt_20
;
Keyboard_Scan:	; Scans Keyboard for Key depressed
;
; Do Keyboard Scan (Ref. KeyBoard Variables)
; ( Rows 0,1,2,3 / Col 0,1,2,3,4,5 )

Debounce	Equ	6	; Debounce Time

	bcf	Row0F		; Set Row0F = 0	RowOutput to '1110'
	bsf	Row1F		; Set Row1F = 1
	bsf	Row2F		; Set Row2F = 1
	bsf	JenableF	; Set JenableF = 1
	nop
	nop
R0_C0:
	btfsc	Column0F	; If Column0F = 1 then Go To R0_C1
	goto	R0_C1
	movf	Key00T,F	; If Key00T = 0 then Set Key00F = 1
	btfsc	STATUS,Z
	bsf	Key00F
	movlw	Debounce	; Set Key00T = 'Debounce Time'
	movwf	Key00T
R0_C1:
	btfsc	Column1F	; If Column1F = 1 then Go To R0_C2
	goto	R0_C2
	movf	Key01T,F	; If Key01T = 0 then Set Key01F = 1
	btfsc	STATUS,Z
	bsf	Key01F
	movlw	Debounce	; Set Key01T = 'Debounce Time'
	movwf	Key01T
R0_C2:
	btfsc	Column2F	; If Column2F = 1 then Go To R0_C3
	goto	R0_C3
	movf	Key02T,F	; If Key02T = 0 then Set Key02F = 1
	btfsc	STATUS,Z
	bsf	Key02F
	movlw	Debounce	; Set Key02T = 'Debounce Time'
	movwf	Key02T
R0_C3:
	btfsc	Column3F	; If Column3F = 1 then Go To R0_C4
	goto	R0_C4
	movf	Key03T,F	; If Key03T = 0 then Set Key03F = 1
	btfsc	STATUS,Z
	bsf	Key03F
	movlw	Debounce	; Set Key03T = 'Debounce Time'
	movwf	Key03T
R0_C4:
	btfsc	Column4F	; If Column4F = 1 then Go To R0_C5
	goto	R0_C5
	movf	Key04T,F	; If Key04T = 0 then Set Key04F = 1
	btfsc	STATUS,Z
	bsf	Key04F
	movlw	Debounce	; Set Key04T = 'Debounce Time'
	movwf	Key04T
R0_C5:
	bsf	Row0F		; Set Row0F = 1	RowOutput to '1101'
	bcf	Row1F		; Set Row1F = 0
	bsf	Row2F		; Set Row2F = 1
	bsf	JenableF	; Set JenableF = 1
	nop
	nop
R1_C0:
	btfsc	Column0F	; If Column0F = 1 then Go To R1_C1
	goto	R1_C1
	movf	Key10T,F	; If Key10T = 0 then Set Key10F = 1
	btfsc	STATUS,Z
	bsf	Key10F
	movlw	Debounce	; Set Key10T = 'Debounce Time'
	movwf	Key10T
R1_C1:
	btfsc	Column1F	; If Column1F = 1 then Go To R1_C2
	goto	R1_C2
	movf	Key11T,F	; If Key11T = 0 then Set Key11F = 1
	btfsc	STATUS,Z
	bsf	Key11F
	movlw	Debounce	; Set Key11T = 'Debounce Time'
	movwf	Key11T
R1_C2:
	btfsc	Column2F	; If Column2F = 1 then Go To R1_C3
	goto	R1_C3
	movf	Key12T,F	; If Key12T = 0 then Set Key12F = 1
	btfsc	STATUS,Z
	bsf	Key12F
	movlw	Debounce	; Set Key12T = 'Debounce Time'
	movwf	Key12T
R1_C3:
	btfsc	Column3F	; If Column3F = 1 then Go To R1_C4
	goto	R1_C4
	movf	Key13T,F	; If Key13T = 0 then Set Key13F = 1
	btfsc	STATUS,Z
	bsf	Key13F
	movlw	Debounce	; Set Key13T = 'Debounce Time'
	movwf	Key13T
R1_C4:
	btfsc	Column4F	; If Column4F = 1 then Go To R1_C5
	goto	R1_C5
	movf	Key14T,F	; If Key14T = 0 then Set Key14F = 1
	btfsc	STATUS,Z
	bsf	Key14F
	movlw	Debounce	; Set Key14T = 'Debounce Time'
	movwf	Key14T
R1_C5:
	btfsc	Column5F	; If Column5F = 1 then Go To R1_C6
	goto	R1_C6
	movf	Key15T,F	; If Key15T = 0 then Set Key15F = 1
	btfsc	STATUS,Z
	bsf	Key15F
	movlw	Debounce	; Set Key15T = 'Debounce Time'
	movwf	Key15T
R1_C6:
	bsf	Row0F		; Set Row0F = 1	RowOutput to '1011'
	bsf	Row1F		; Set Row1F = 1
	bcf	Row2F		; Set Row2F = 0
	bsf	JenableF	; Set JenableF = 1
	nop
	nop
R2_C0:
	btfsc	Column0F	; If Column0F = 1 then Go To R2_C1
	goto	R2_C1
	movf	Key20T,F	; If Key20T = 0 then Set Key20F = 1
	btfsc	STATUS,Z
	bsf	Key20F
	movlw	Debounce	; Set Key20T = 'Debounce Time'
	movwf	Key20T
R2_C1:
	btfsc	Column1F	; If Column1F = 1 then Go To R2_C2
	goto	R2_C2
	movf	Key21T,F	; If Key21T = 0 then Set Key21F = 1
	btfsc	STATUS,Z
	bsf	Key21F
	movlw	Debounce	; Set Key21T = 'Debounce Time'
	movwf	Key21T
R2_C2:
	btfsc	Column2F	; If Column2F = 1 then Go To R2_C3
	goto	R2_C3
	movf	Key22T,F	; If Key22T = 0 then Set Key22F = 1
	btfsc	STATUS,Z
	bsf	Key22F
	movlw	Debounce	; Set Key22T = 'Debounce Time'
	movwf	Key22T
R2_C3:
	btfsc	Column3F	; If Column3F = 1 then Go To R2_C4
	goto	R2_C4
	movf	Key23T,F	; If Key23T = 0 then Set Key23F = 1
	btfsc	STATUS,Z
	bsf	Key23F
	movlw	Debounce	; Set Key23T = 'Debounce Time'
	movwf	Key23T
R2_C4:
	bsf	Row0F		; Set Row0F = 1	RowOutput to '0111'
	bsf	Row1F		; Set Row1F = 1
	bsf	Row2F		; Set Row2F = 1
	bcf	JenableF	; Set JenableF = 0
;
	bcf	SwitchAF	; Set SwitchAF = 0	' initialize variables
	bcf	SwitchBF	; Set SwitchBF = 0
	bcf	SwitchCF	; Set SwitchCF = 0
	bcf	SwitchDF	; Set SwitchDF = 0
	bcf	SwitchEF	; Set SwitchEF = 0
;
	btfss	Column0F	; If Column0F = 0 then Set SwitchAF = 1	' Set variables
	bsf	SwitchAF
	btfss	Column1F	; If Column1F = 0 then Set SwitchBF = 1
	bsf	SwitchBF
	btfss	Column2F	; If Column2F = 0 then Set SwitchCF = 1
	bsf	SwitchCF
	btfss	Column3F	; If Column3F = 0 then Set SwitchDF = 1
	bsf	SwitchDF
	btfss	Column4F	; If Column4F = 0 then Set SwitchEF = 1
	bsf	SwitchEF
;
	btfsc	Column5F	; If Column5F = 0 then Go To R3_C6   ' Remote Clock Sw
	goto	R3_C6
	movf	KeySwT,F	; If KeySwT = 0 then Set KeySwF = 1
	btfsc	STATUS,Z
	bsf	KeySwF
	movlw	Debounce	; Set KeySwT = 'Debounce Time'
	movwf	KeySwT
R3_C6:
;
	bsf	JenableF		; Set JenableF = 1, Turn All Rows Off
;
	movlw	KeySwT-Key00T+1		; Decrement Keyboard Timers
	movwf	IntCount
	movlw	Key00T
	movwf	FSR
Key_Scan50:
	movf	INDF,F
	btfss	STATUS,Z
	decf	INDF,F
	incf	FSR,F
	decfsz	IntCount,F
	goto	Key_Scan50
;
	goto	Interrupt_30
;
Clock_OnOff:	; Toggle Game Clock On/Off, Update Game Clock LED
;
	btfsc	KeySwF	; If KeySwF = 1 then
	goto	Int_310	;       GoTo Int_310      Process Clock On/Off Key 
	btfss	Key13F	; If Key13F = 0 then Go To Int_400	' in Interrupt
	goto	Int_400
Int_310:
	bcf	KeySwF	; KeySwF = 0
	bcf	Key13F	; Key13F=0
	btfsc	BusyMainF	; If BusyMainF = 1 then Go To Int_400
	goto	Int_400	;   Skip if Main Pgm is active
	btfss	ClkOnF	; If ClkOnF = 0 then Go To Int_330
	goto	Int_330	;  Toggle ClkOnF/Led2F
;
	bcf	ClkOnF	; Set  ClkOnF = 0
	bcf	Led2F	; Set Led2F = 0
	bcf	ColonOnF	; Set ColonOnF = 0
	bcf	A00010H,1	; send new colon data
	bsf	A00010F
	goto	Int_400	; Go To Int_400
Int_330:
	btfsc	ClockNot0F	; Ck clock not 0  ***** added
	bsf	ClkOnF		; Set  ClkOnF = 1
	btfsc	ClockNot0F	; Ck clock not 0
	bsf	Led2F		; Set Led2F = 1
Int_400:
	goto	Interrupt_40
;
Game_Clock:
;
	btfss	ClkOnF		; If 'ClkOnF'' = 0 then Go To Int_500	Game Clock on?
	goto	Int_500
	movf	ClockTicks,F	; If ClockTicks = 0 then Go To Int_410  Counter for .1 sec
	btfsc	STATUS,Z
	goto	Int_410
	decfsz	ClockTicks,F	; Dec 'ClockTicks'
	goto	Int_500		; If ClockTicks <> 0 then Go To Int_500
Int_410:
	movlw	5		; ClockTicks = 5	' 1/10 sec. interval
	movwf	ClockTicks
	call	Dec_Tenths	; Call Dec_Tenths	' Dec Game Clock
	movf	ColonTimer,F	; If 'ColonTimer' not = 0 then Dec 'Colon Timer'
	btfsc	STATUS,Z
	goto	Int_420
	decfsz	ColonTimer,F
	goto	Int_450		; If ColonTimer <> 0 then Go To Int_450	' Flash Colon
Int_420:
;	movlw	5		; Set 'ColonTimer' =  5	,  1/2 Second
;	movwf	ColonTimer
;	btfsc	ColonOnF	; If ColonOnF = 1 then Go To Int_430
;	goto	Int_430
;	bsf	ColonOnF	; Set ColonOnF = 1
;	goto	Int_450		; Go To Int_450
;Int_430:
	bcf	ColonOnF	; Set ColonOnF = 0
Int_450:			;Check for clock decmented to zero
;
	btfsc	ClockNot0F	; Skip if clock not 0
	goto	Int_470
;
;	movf	ClockStatus,W	; If ClockStatus <> 4 then Go To Int_470
;	sublw	4
;	btfss	STATUS,Z
;	goto	Int_470
;
	clrf	ClockTicks	; Set 'ClockTicks' = 0
	clrf	ClockTicksAdj
	clrf	Tenthsec	; Set 'Tenthsec' = 0
	bcf	ClkOnF		; Set 'ClkOnF' = 0
	bsf	GameHornF	; Set 'GameHornF' = 1
	bcf	ColonOnF	; Set ColonOnF = 0
	clrf	ColonTimer	; Set 'ColonTimer' = 0 Second
	bcf	Led2F		; Set Led2F = 0
	goto	Int_480
Int_470:			; Adjust clock ticks
	bsf	Led2F
	movf	ClockStatus,F	; seconds or higher changed?
	btfsc	STATUS,Z
	goto	Int_480
	bsf	ColonOnF
	movlw	5
	movwf	ColonTimer
	movf	ClockTicksAdj,W	; Adj counter = 0?
	btfsc	STATUS,Z
	goto	Int_475
	decf	ClockTicksAdj,F
	goto	Int_480
Int_475:
	movlw	ClockAdj_Value	; reset adj counter
	movwf	ClockTicksAdj
	movlw	4		; adj ticks counter
	movwf	ClockTicks
;
Int_480:
;
	call	Clock_Module	; Call Clock_Module
Int_500:
	goto	Interrupt_50
;
Horn_Processing:
;
	btfsc	GameHornF	; If GameHornF = 1 then Go To Int_520   ' Turn Horn On ?
	goto	Int_520
	btfss	HornF		; If HornF = 0 then Go To Int_550
	goto	Int_550
Int_520:
	bcf	GameHornF	; Set 'GameHornF' = 0  ' Turn Horn Flags Off
	bcf	HornF		; Set 'HornF' = 0
	movf	HornTimer,F	; If HornTimer <> 0 then Go To Int_550   Horn Timers On
	btfss	STATUS,Z
	goto	Int_550
	movf	HornDisableTimer,F	; If HornDisableTimer <> 0 then Go To Int_550
	btfss	STATUS,Z
	goto	Int_550
	movlw	30		; Set 'HornTimer' = 30,   3 Seconds
	movwf	HornTimer
Int_550:
	movf	HornTimer,F	; If HornTimer = 0 then Go To Int_570  Turn horn On/Off
	btfsc	STATUS,Z
	goto	Int_570
	btfsc	HornOnF		; If HornOnF = 1 then Go To Int_600
	goto	Int_600
	bsf	HornOnF		; HornOnF = 1
	bsf	A00000H,1	; Set A00000H(D1) = 1
	bsf	A00001H,1	; Set A00001H(D1) = 1
	goto	Int_580		; Go To Int_580
Int_570:
	btfss	HornOnF		; If HornOnF = 0 then Go To Int_600
	goto	Int_600
	bcf	HornOnF		; HornOnF = 0
	bcf	A00000H,1	; Set A00000H(D1) = 0
	bcf	A00001H,1	; Set A00001H(D1) = 0
Int_580:
	bsf	A00000F		; Set A00000F = 1
	bsf	A00001F		; Set A00001F = 1
;
Int_600:
	goto	Interrupt_60
;
;
Send_Serial_Data:
;
	btfsc	A00100F		; Patch to send data to Shot Timer card
	goto	SPatch10
	btfsc	A00101F
	goto	SPatch20
	btfsc	A00110F
	goto	SPatch30
	btfsc	A00111F
	goto	SPatch40
;
	clrf	IntWork		; IntWork = 0
Send00000:
	btfss	A00000F		; If A00000F = 0 then Go To Send00001
	goto	Send00001
	bcf	A00000F		; Set A00000F = 0
	goto	Send99		; Go to Send99
Send00001:
	incf	IntWork,F	; Inc IntWork
	btfss	A00001F		; If A00001F = 0 then Go To Send00010
	goto	Send00010
	bcf	A00001F		; Set A00001F = 0
	goto	Send99		; Go to Send99
Send00010:
	incf	IntWork,F	; Inc IntWork
	btfss	A00010F		; If A00010F = 0 then Go To Send00011
	goto	Send00011
	bcf	A00010F		; Set A00010F = 0
	goto	Send99		; Go to Send99
Send00011:
	incf	IntWork,F	; Inc IntWork
	btfss	A00011F		; If A00011F = 0 then Go To Send01000
	goto	Send01000
	bcf	A00011F		; Set A00011F = 0
	goto	Send99		; Go to Send99
Send01000:
	incf	IntWork,F	; Inc IntWork
	btfss	A01000F		; If A01000F = 0 then Go To Send01001
	goto	Send01001
	bcf	A01000F		; Set A01000F = 0
	bsf	A00100F
	goto	Send99		; Go to Send99
Send01001:
	incf	IntWork,F	; Inc IntWork
	btfss	A01001F		; If A01001F = 0 then Go To Send01010
	goto	Send01010
	bcf	A01001F		; Set A01001F = 0
	bsf	A00101F
	goto	Send99		; Go to Send99
Send01010:
	incf	IntWork,F	; Inc IntWork
	btfss	A01010F		; If A01010F = 0 then Go To Send01011
	goto	Send01011
	bcf	A01010F		; Set A01010F = 0
	bsf	A00110F
	goto	Send99		; Go to Send99
Send01011:
	incf	IntWork,F	; Inc IntWork
	btfss	A01011F		; If A01011F = 0 then Go To Send01100
	goto	Send01100
	bcf	A01011F		; Set A01011F = 0
	bsf	A00111F
	goto	Send99		; Go to Send99
Send01100:
	incf	IntWork,F	; Inc IntWork
	btfss	A01100F		; If A01100F = 0 then Go To Send01101
	goto	Send01101
	bcf	A01100F		; Set A01100F = 0
	goto	Send99		; Go to Send99
Send01101:
	incf	IntWork,F	; Inc IntWork
	btfss	A01101F		; If A01101F = 0 then Go To Send01110
	goto	Send01110
	bcf	A01101F		; Set A01101F = 0
	goto	Send99		; Go to Send99
Send01110:
	incf	IntWork,F	; Inc IntWork
	btfss	A01110F		; If A01110F = 0 then Go To Send01111
	goto	Send01111
	bcf	A01110F		; Set A01110F = 0
	goto	Send99		; Go to Send99
Send01111:
	incf	IntWork,F	; Inc IntWork
	btfss	A01111F		; If A01111F = 0 then Go To Send90
	goto	Send90
	bcf	A01111F		; Set A01111F = 0
	goto	Send99		; Go to Send99
Send90:
	goto	Interrupt_90	; No serial data to send
Send99:
	rlf	IntWork,F	; Shift Left  IntWork		' * 2
	bcf	IntWork,0
	movlw	A00000H		; IntWork = IntWork + Offset Address (A00000H)
	addwf	IntWork,W
	movwf	FSR		; FSR = IntWork, IntWork points to selected data
;
	movf	INDF,W		; IntWorkH =  INDF, Address Indexed by FSR
	movwf	IntWorkH
	incf	FSR,F		; increment FSR
	movf	INDF,W		; IntWorkL =  INDF, Address Indexed by FSR
	movwf	IntWorkL
;
	Call Send_Byte
	movf	IntWorkH,W	; IntWorkL = IntWorkH
	movwf	IntWorkL
	Call Send_Byte
;
	goto	Interrupt_90
;
;
SPatch10:			; Patch to send data to Shot Timer Card
;
	bcf	A00100F
	movf	A01000H,W
	movwf	IntWorkH
	movf	A01000L,W
	movwf	IntWorkL
	goto	SPatch90
;
SPatch20:
;
	bcf	A00101F
	movf	A01001H,W
	movwf	IntWorkH
	movf	A01001L,W
	movwf	IntWorkL
	goto	SPatch90
;
SPatch30:
;
	bcf	A00110F
	movf	A01010H,W
	movwf	IntWorkH
	movf	A01010L,W
	movwf	IntWorkL
	goto	SPatch90
;
SPatch40:
;
	bcf	A00111F
	movf	A01011H,W
	movwf	IntWorkH
	movf	A01011L,W
	movwf	IntWorkL
	goto	SPatch90
;
SPatch90
;
	bsf	IntWorkH,4
	bcf	IntWorkH,5
;
	Call Send_Byte
	movf	IntWorkH,W	; IntWorkL = IntWorkH
	movwf	IntWorkL
	Call Send_Byte
;
	goto	Interrupt_90
;
;
; Subroutines:
;
;	------------------------
;	Send_All	' Used by Startup & Main
;	Clock_Reset	' Used by Main
;	Clk_Cleanup	' Used by Clock_Reset & Main
;	Dec_Tenths	' Used by Interrupt
;	Dec_Sec		' Used by Main & Interrupt
;	Dec_Min		' Used by Main & Interrupt
;	Clock_Module	' Used by Startup, Main & Interrupt
;	Segment_Decode	' Used by Clock_Module/Score_Module
;			' Note: cannot cross page boundry
;	Bullet_Decode	' Used by Score_Module   Note: cannot cross page boundry
;	Bullet2_Decode	' Used by Score Module   Note: cannot cross page boundry
;	Bullet3_Decode	' Used by Score Module   Note: cannot cross page boundry
;	Bullet4_Decode	' Used by Score Module   Note: cannot cross page boundry
;	Delay_Msec	' Used by Startup & Main
;	Score_Module	' Used by Startup & Main
;	Misc_Module	' Used by Startup & Main
;	Score_Off	' Used by Startup & Main
;	Score_ON	' Used by Startup & Main
;	Score_Control	' Used by Startup & Main
;	Lamp_Test	' Used by Main
;
;	Send_Byte	' Used by Interrupt
;	Serial_Delay	' Used by Interrupt
;	------------------------
;
Send_All:	; Turn bit on to send all serial data
;
	bsf	A00000F	; Set 'A00000F' = 1
	bsf	A00001F	; Set 'A00001F' = 1
	bsf	A00010F	; Set 'A00010F' = 1
	bsf	A00011F	; Set 'A00011F' = 1
	bsf	A01000F	; Set 'A01000F' = 1
	bsf	A01001F	; Set 'A01001F' = 1
	bsf	A01010F	; Set 'A01010F' = 1
	bsf	A01011F	; Set 'A01011F' = 1
	bsf	A01100F	; Set 'A01100F' = 1
	bsf	A01101F	; Set 'A01101F' = 1
	bsf	A01111F	; Set 'A01111F' = 1
	Return
;
Clock_Reset:
;
	btfsc	SwitchCF	; If SwitchCF = 1 then Go To Clock_ResetH, Hours=yes(1)
	goto	Clock_ResetH	
	movlw	(256-9)		; If Min10 > 8 then
	addwf	Min10s,W
	btfss	STATUS,C
	goto	Clk_Res1
	movlw	3			; Min10 = 3
	goto	Clk_Res10		; Go To Clk_Res10
					; End If
Clk_Res1:
	addlw	3		; If Min10 > 5 then
	btfss	STATUS,C
	goto	Clk_Res3
	movlw	9			; Min10 = 9
	goto	Clk_Res10		; Go To Clk_Res10
					; End If
Clk_Res3:
	addlw	3		; If Min10 > 2 then
	btfss	STATUS,C
	goto	Clk_Res5
	movlw	6			; Min10 = 6
	goto	Clk_Res10		; Go To Clk_Res10
					; End If
Clk_Res5:
	movlw	3		; Min10 = 3
Clk_Res10:
	movwf	Min10s
;
	clrf	Hours		; Hours = 0
	goto	Clk_Res_End	; Go to Clk_Res_End
;
Clock_ResetH:
	movlw	(256-3)		; If Min10>2
	addwf	Min10s,W
	btfss	STATUS,C
	goto	Clk_Res50
					; Then
	clrf	Min10s				; Min10 = 0
	incf	Hours,F			; Hours = Hours + 1
	movf	Hours,w				; If Hours > 9 then
	addlw	(256-10)
	btfss	STATUS,C
	goto	Clk_Res_End
	clrf	Hours						; Hours = 0
								; Min10 = 3
						; End If
Clk_Res50:				; Else
	movlw	3				; Min10 = 3
	movwf	Min10s
				; End If
Clk_Res_End:
	bsf	ClockNot0F	; ClockNot0F = 1
	clrf	Sec01s		; Sec01 = 0
	clrf	Sec10s		; Sec10 = 0
	clrf	Min01s		; Min01 = 0
;
Clk_Cleanup:
;
	movlw	5
	movwf	ClockTicks
	movlw	ClockAdj_Value
	movwf	ClockTicksAdj
	movlw	9
	movwf	Tenthsec
	clrf	ClockTicks	; ClockTicks = 0
	clrf	Tenthsec	; Tenthsec = 0
	clrf	ColonTimer	; ColonTimer = 0
	bcf	ClkOnF		; ClkOnF = 0
	bcf	GameHornF	; GameHornF = 0
	bcf	HornF		; HornF = 0
	bcf	ColonOnF
	bcf	HornOnF
	return			; Return
;
Dec_Tenths:	; Decrement Clock 1/10 Second 
;
	clrf	ClockStatus	; ClockStatus = 0
	movf	Tenthsec,F	; If Tenthsec = 0 then
	btfss	STATUS,Z
	goto	Dec_Tenths01
	movlw	9			; Tenthsec = 9
	movwf	Tenthsec
	goto	Dec_Sec			; Go To Dec_Sec
Dec_Tenths01:
	decf	Tenthsec,F	; Tenthsec = Tenthsec - 1
	goto	Dec_End		; Go To Dec_End
;
Dec_Sec:	; Decrement Clock Seconds
;
	incf	ClockStatus,F	; ClockStatus = 1
	movf	Sec01s,F		; If Sec01 = 0 then
	btfss	STATUS,Z
	goto	Dec_Sec01
	movlw	9			; Sec01 = 9
	movwf	Sec01s
	goto	Dec_Sec1		; Go To Dec_Sec1
				; End if
Dec_Sec01:
	decf	Sec01s,F	; Sec01 = Sec01 - 1
	goto	Dec_End		; Go To Dec_End
Dec_Sec1:
	movf	Sec10s,F	; If Sec10 = 0 then
	btfss	STATUS,Z
	goto	Dec_Sec10
	movlw	5			; Sec10 = 5
	movwf	Sec10s
	goto	Dec_Min		; Go To Dec_Min
				; End if
Dec_Sec10:
	decf	Sec10s,F	; Sec10 = Sec10 - 1
	goto	Dec_End		; Go To Dec_End
;
Dec_Min:			; Decrement Clock Minutes
	incf	ClockStatus,F	; ClockStatus = 2
	movf	Min01s,F	; If Min01 = 0 then
	btfss	STATUS,Z
	goto	Dec_Min01
	movlw	9			; Min01 = 9
	movwf	Min01s
	goto	Dec_Min1		; Go To Dec_Min1
				; End If
Dec_Min01:
	decf	Min01s,F	; Min01 = Min01 - 1
	goto	Dec_End		; Go to Dec_End
Dec_Min1:
	movf	Min10s,F	; If Min10 = 0 then
	btfss	STATUS,Z
	goto	Dec_Min10
	movlw	5			; Min10 = 5
	movwf	Min10s
	goto	Dec_Hour		; Go to Dec_Hour
				; End If
Dec_Min10:
	decf	Min10s,F	; Min10 = Min10 - 1
	goto	Dec_End		; Go to Dec_End
Dec_Hour:
	incf	ClockStatus,F	; ClockStatus = 3
	movf	Hours,F		; If Hours = 0 then Go To Dec_Err
	btfsc	STATUS,Z
	goto	Dec_Err
;	
	decf	Hours,F		; Hours = Hours - 1
	goto	Dec_End		; Go to Dec_End
;
Dec_End:			; Test for 0:00:00
;
	bsf	ClockNot0F	; ClockNot0F = 1
;
	movf	Sec01s,W	; If Sec01 <> 0 Then Go To Dec_End1
	iorwf	Sec10s,W	; If Sec10 <> 0 Then Go To Dec_End1
	iorwf	Min01s,W	; If Min01 <> 0 Then Go To Dec_End1
	iorwf	Min10s,W	; If Min10 <> 0 Then Go To Dec_End1
	iorwf	Hours,W		; If Hours <> 0 Then Go To Dec_End1
	btfss	STATUS,Z
	goto	Dec_End1
;
Dec_Err:		; Clock error, set to 0:00:00
	incf	ClockStatus,F	; ClockStatus = 4
	bcf	ClockNot0F	; ClockNot0F = 0
	clrf	Sec01s		; Sec01 = 0
	clrf	Sec10s		; Sec10 = 0
	clrf	Min01s		; Min01 = 0
	clrf	Min10s		; Min10 = 0
	clrf	Hours		; Hours = 0
;
Dec_End1:
	Return
;
;
Clock_Module:	; Setup the Serial Output Variables for the Clock Module
;
	bcf	A00000F
	bcf	A00001F
	bcf	A00010F
;
	btfsc	SwitchBF	;If SwitchBF = 1 then Go To Clock_Module1
	goto	Clock_Module1

		; J1B = 0, 5 Digit Clock
;
		; A00000H / L		Horn, Sec10s, Sec01s
		; A00001H / L		Horn, Min10s,Min01s
		; A00010H / L		Colon(i), Hour1(a-h)
		; A00011H / L		On_Off(i), Dim(h), N/U(a-g)
;
	movf	Sec10s,W	; A00000L = Sec10
	movwf	A00000L
	swapf	A00000L,F	; Swap Hi/Lo Nibble A00000L
	movf	Sec01s,W	; A00000L = A00000L OR Sec01
	iorwf	A00000L,F
	movlw	B'10000000'	; A00000H = 10000000B
	movwf	A00000H
	btfsc	A00000L,7	; If A00000L(D7) = 1 Then Set A00000H(D0) = 1
	bsf	A00000H,0
	bcf	A00000L,7	; Set A00000L(D7) = 0
	btfsc	HornOnF		; If HornOnF = 1 then Set A00000H(D1) = 1
	bsf	A00000H,1
	bsf	A00000F		; A00000F = 1
;
	movf	Min10s,W	; A00001L = Min10
	movwf	A00001L
	swapf	A00001L,F	; Swap Hi/Lo Nibble A00001L
	movf	Min01s,W	; A00001L = A00001L OR Min01
	iorwf	A00001L,F
	movlw	B'10000100'	; A00001H = 10000100B
	movwf	A00001H
	btfsc	A00001L,7	; If A00001L(D7) = 1 Then Set A00001H(D0) = 1
	bsf	A00001H,0
	bcf	A00001L,7	; Set A00001L(D7) = 0
	btfsc	HornOnF		; If HornOnF = 1 then Set A00001H(D1) = 1
	bsf	A00001H,1
	bsf	A00001F		; A00001F = 1
;
	goto	Clock_Mod_End	; Go To Clock_Mod_End
;
Clock_Module1:
;
		; J1B =  1, 3 Digit Clock
;
		; A00000H / L		Horn, Min10s,Min01s
		; A00001H / L		Horn, N/U, N/U
		; A00010H / L		Colon(i), Hour1(a-h)
		; A00011H / L		On_Off(i), Dim(h), N/U(a-g)
;
	movf	Hours,W	; If Hours = 0 AND Min10s = 0 AND MIN01s = 0
	iorwf	Min10s,W
	iorwf	Min01s,W
	btfss	STATUS,Z
	goto	Clk_Mod20
			; Then
	movf	Sec10s,W	; A00000L = Sec10
	movwf	A00000L
	swapf	A00000L,F	; Swap Hi/Lo Nibble A00000L
	movf	Sec01s,W	; A00000L = A00000L OR Sec01
	iorwf	A00000L,F
	movlw	B'10000000'	; A00000H = 10000000B
	movwf	A00000H
	btfsc	A00000L,7	; If A00000L(D7) = 1 Then Set A00000H(D0) = 1
	bsf	A00000H,0
	bcf	A00000L,7			; Set A00000L(D7) = 0
	goto	Clk_Mod25
Clk_Mod20:		; Else
	movf	Min10s,W	; A00000L = Min10
	movwf	A00000L
	swapf	A00000L,F	; Swap Hi/Lo Nibble A00000L
	movf	Min01s,W	; A00000L = A00000L OR Min01
	iorwf	A00000L,F
	movlw	B'10000000'	; A00000H = 10000000B
	movwf	A00000H
	btfsc	A00000L,7	; If A00000L(D7) = 1 Then Set A00000H(D0) = 1
	bsf	A00000H,0
	bcf	A00000L,7	; Set A00000L(D7) = 0
			; End If
Clk_Mod25:
	btfsc	HornOnF		; If HornOnF = 1 then Set A00000H(D1) = 1
	bsf	A00000H,1
	bsf	A00000F		; A00000F = 1
;
	clrf	A00001L		; A00001L = 0
	movlw	B'10000100'	; A00001H = 10000100B
	movwf	A00001H
	btfsc	HornOnF		; If HornOnF = 1 then Set A00001H(D1) = 1
	bsf	A00001H,1
	bsf	A00001F		; A00001F = 1
;
Clock_Mod_End:
;
	movf	Hours,W		; Call Segment_Decode with W = Hours
	btfsc	STATUS,Z	; blank on zero
	goto	Clk_Mod30
	call	Segment_Decode
Clk_Mod30:
	movwf	A00010L		; A00010L = W
	movlw	B'10001000'	; A00010H = 10001000
	movwf	A00010H
	btfsc	A00010L,7	; If A00010L(D7) = 1 then Set A00010H(D0) = 1
	bsf	A00010H,0
	bcf	A00010L,7	; Set A00010L(D7) = 0
	btfsc	ColonOnF	; If ColonOnF = 1 then Set A00010H(D1) = 1
	bsf	A00010H,1
	bsf	A00010F		; A00010F = 1
;
	Return
;
;
Score_Module: 	; Setup the Serial Output Variables for the Score Module
;
	bcf	A01000F
	bcf	A01001F
	bcf	A01010F
;
	btfsc	SwitchAF	;If SwitchAF = 1 then Go To Score_Module1 ' Scores 0-99
	goto	Score_Module1
;
	; J1A = 0, 0 - 19 Score
	; A01000H / L			Home10, Inn01, Home01
	; A01001H / L			Guest10, Inn10, Guest01
	; A01010H / L			Hits(i), Errors(h), Outs(fg), 
	;				Strikes(de) , Balls(abc)
	; A01011H / L			On_Off(i), Dim(h), N/U(a-g)
;
	movf	Inn01,W		; A01000L = Inn01
	movwf	A01000L
	swapf	A01000L,W	; Swap Hi/Lo Nibble of A01000L
	iorwf	Home01,W	; A01000L = A01000L OR Home01
	movwf	A01000L
	movlw	B'10100000'	; A01000H = 10100000B
	movwf	A01000H
	movf	Home10,F	; If Home10 <> 0 Then Set 'A01000H(D1)' = 1
	btfss	STATUS,Z
	bsf	A01000H,1
	btfsc	A01000L,7	; If 'A01000L(D7)' = 1 then Set 'A01000H(D0)' = 1
	bsf	A01000H,0
	bcf	A01000L,7	; Set 'A01000L(D7)' = 0
	bsf	A01000F		; Set 'A01000F' = 1
;	
	movf	Inn10,W		; A01001L = Inn10
	movwf	A01001L
	swapf	A01001L,W	; Swap Hi/Lo Nibble of A01000L
	iorwf	Guest01,W	; A01001L = A01001L OR Guest01
	movwf	A01001L
	movlw	B'10100100'	; A01001H = 10100100B
	movwf	A01001H
	movf	Guest10,F	; If Guest10 <> 0 Then Set 'A01001H(D1)' = 1
	btfss	STATUS,Z
	bsf	A01001H,1
	btfsc	A01001L,7	; If 'A01001L(D7)' = 1 then Set 'A01001H(D0)' = 1
	bsf	A01001H,0
	bcf	A01001L,7	; Set 'A01001L(D7)' = 0
	bsf	A01001F		; Set 'A01001F' = 1
;
	movf	Balls,W		; Decoded Balls to A01010L(D0-D2)
	call	Bullet_Decode
	andlw	b'00000111'
	movwf	A01010L
;
	movf	Strikes,W	; Decoded Strikes to A01010L(D3-D4)
	call	Bullet_Decode
	movwf	WorkL
	swapf	WorkL,F
	bcf	STATUS,C
	rrf	WorkL,W
	andlw	b'00011000'
	iorwf	A01010L,F
;
	movf	Outs,W		; Decoded Outs to A01010L(D5-D6)
	call	Bullet_Decode
	movwf	WorkL
	swapf	WorkL,F
	bcf	STATUS,C
	rlf	WorkL,W
	andlw	b'01100000'
	iorwf	A01010L,F
;
	movf	A01010H,W	; A01010H = A01010H OR 10101011B
	iorlw	B'10101011'
	andlw	B'10101011'	; A01010H = A01010H AND 10101011B
	movwf	A01010H
	movf	ErrorsCounter,F	; If ErrorsCounter = 0 then Set A01010H(D0) = 0
	btfsc	STATUS,Z
	bcf	A01010H,0
	movf	HitsCounter,F	; If HitsCounter = 0 then Set A01010H(D1) = 0
	btfsc	STATUS,Z
	bcf	A01010H,1
	bsf	A01010F
;
	goto	Score_Module90
;
Score_Module1:
;
	; J1A = 1, 0 - 99 Score
;
	; A01000H / L			Inn10, Home10, Home01
	; A01001H / L			Errors, Guest10, Guest01
	; A01010H / L			Hits(i), Inn01(abcdefgh)
	; A01011H / L			On_Off(i), Dim(h),Outs(fg), 
	;				Strikes(de),Balls(abc)

	movf	Home10,W	; A01000L = Home10
	movwf	A01000L
	swapf	A01000L,W	; Swap Hi/Lo Nibble of A01000L
	iorwf	Home01,W	; A01000L = A01000L OR Home01
	movwf	A01000L
	movlw	B'10100000'	; A01000H = 10100000B
	movwf	A01000H
	movf	Inn10,F		; If Inn10 <> 0 Then Set 'A01000H(D1)' = 1
	btfss	STATUS,Z
	bsf	A01000H,1
	btfsc	A01000L,7	; If 'A01000L(D7)' = 1 then Set 'A01000H(D0)' = 1
	bsf	A01000H,0
	bcf	A01000L,7	; Set 'A01000L(D7)' = 0
	bsf	A01000F		; Set 'A01000F' = 1

	swapf	Guest10,W	; A01001L = Guest10
				; Swap Hi/Lo Nibble of A01000L
	iorwf	Guest01,W	; A01001L = A01001L OR Guest01
	movwf	A01001L
	movf	A01001H,W	; A01001H = A01000H OR 10100111B
	iorlw	B'10100100'
	andlw	B'10100110'	; A01001H = A01001 AND 10100111B
	movwf	A01001H
	movf	ErrorsCounter,F	; If ErrsCounter = 0 then Set A01001H(D1) = 0
	btfsc	STATUS,Z
	bcf	A01001H,1 
	btfsc	A01001L,7	; If 'A01001L(D7)' = 1 then Set 'A01001H(D0)' = 1
	bsf	A01001H,0
	bcf	A01001L,7	; Set 'A01001L(D7)' = 0
	bsf	A01001F		; Set 'A01001F' = 1

	movf	Inn01,W		; A01010L =  10111111B	' Decode Innings 0-19
	call	Segment_Decode
	movwf	A01010L
	movf	A01010H,W	; A01010H = A01010H OR 10101010
	iorlw	B'10101010'
	andlw	B'10101010'	; A01010H = A01010H AND 10101010
	movwf	A01010H
	btfsc	A01010L,7	; If A01010L(D7) = 1 then Set A01010H(D0) = 1
	bsf	A01010H,0
	bcf	A01010L,7		; Set A01010L(D7) = 0
	movf	HitsCounter,F	; If HitsCounter = 0 then Set A01010H(D1) = 0
	btfsc	STATUS,Z
	bcf	A01010H,1
	bsf	A01010F		; A01010F = 1

	bcf	A01011F
				; A01011L = 0
	movf	Balls,W		; A01011L(D0-D2) = Balls
	call	Bullet_Decode
	andlw	b'00000111'
	movwf	A01011L
;
	movf	Strikes,W	; Decoded Strikes to A01011L(D3-D4)
	call	Bullet_Decode
	movwf	WorkL
	swapf	WorkL,F
	bcf	STATUS,C
	rrf	WorkL,W
	andlw	b'00011000'
	iorwf	A01011L,F
;
	movf	Outs,W		; Decoded Outs to A01011L(D5-D6)
	call	Bullet_Decode
	movwf	WorkL
	swapf	WorkL,F
	bcf	STATUS,C
	rlf	WorkL,W
	andlw	b'01100000'
	iorwf	A01011L,F
;
	movlw	B'10101100'	; A01011H = 10101100B
	movwf	A01011H
	btfsc	DimF		; If DimF = 1 Then Set 'A01011H(D0) = 1
	bsf	A01011H,0
	btfsc	ScoreOnF	; If ScoreOnF = 1 then Set 'A01011H(D1) = 1
	bsf	A01011H,1
	bsf	A01011F		; Set 'A01011F' = 1
;
Score_Module90:
		Return
;
Misc_Module:		; Setup the Serial Output Variables for the Misc Module
;
; A01100H / L			Hits, Strikes, Balls
; A01101H / L			Errors, N/U, Outs
; A01110H / L			N/U
; A01111H / L			On_Off(i), Dim(h), N/U(a-g)
;
	bcf	A01100F
	bcf	A01101F
;
	movf	Strikes,W	;A01100L = Stikes
	movwf	A01100L
	swapf	A01100L,F	;Swap Hi/Lo Nibble of A01100L
	movf	Balls,W		;A01100L = A01100L OR Balls
	iorwf	A01100L,F
	movf	A01100H,W	; A01100H = A01100H OR 10110000B
	iorlw	B'10110000'
	andlw	B'10110010'	; A01100H = A01100H AND 10110010B
	movwf	A01100H
	movf	HitsCounter,F	; If HitsCounter = 0 Then Set 'A01100H(D1)' = 0
	btfsc	STATUS,Z
	bcf	A01100H,1
	btfsc	A01100L,7	; If 'A01100L(D7)' = 1 then Set 'A01100H(D0)' = 1
	bsf	A01100H,0
	bcf	A01100L,7	; Set 'A01100L(D7)' = 0
	bsf	A01100F		; Set 'A01100F' = 1
;
	movf	Outs,W		;A01101L = Outs
	movwf	A01101L
	movf	A01101H,W	; A01101H = A01101H OR 10110100B
	iorlw	B'10110100'
	andlw	B'10110110'	; A01101H = A01101H AND 10110110B
	movwf	A01101H
	movf	ErrorsCounter,F	; If ErrorsCounter = 0 Then Set 'A01101H(D1)' = 0
	btfsc	STATUS,Z
	bcf	A01101H,1
	btfsc	A01101L,7	; If 'A01101L(D7)' = 1 then Set 'A01101H(D0)' = 1
	bsf	A01101H,0
	bcf	A01101L,7	; Set 'A01101L(D7) = 0
	bsf	A01101F		; Set 'A01101F' = 1
;
	Return
;
Score_Off:	; Turn scoreboard off
;
	bcf	ScoreOnF	; Set ScoreOnF = 0
	goto	Score_Control
;
Score_On:	; Turn scoreboard on
;
	bsf	ScoreOnF	; Set ScoreOnF = 1
	goto	Score_Control
;
Score_Control:	; Scoreboard On/Off Control plus Dimmer Control
;
	clrf	A00011L		; A00011L = 0		Clock Module
	movlw	B'10001100'	; A00011H = 10001100B
	movwf	A00011H
	btfsc	DimF		; If DimF = 1 Then Set 'A00011H(D0) = 1
	bsf	A00011H,0
	btfsc	ScoreOnF	; If ScoreOnF = 1 then Set 'A00011H(D1) = 1
	bsf	A00011H,1
	bsf	A00011F		; Set 'A00011F' = 1
;
	bcf	A01011L,7	; Set A01011L(D7) = 0	Score Module
	movlw	B'10101100'	; A01011H = 10101100B
	movwf	A01011H
	btfsc	DimF		; If DimF = 1 Then Set 'A01011H(D0) = 1
	bsf	A01011H,0
	btfsc	ScoreOnF	; If ScoreOnF = 1 then Set 'A01011H(D1) = 1
	bsf	A01011H,1
	bsf	A01011F		; Set 'A01011F' = 1
;
	clrf	A01111L		; A01111L = 0			Misc Module
	movlw	B'10111100'	; A01111H = 10111100B
	movwf	A01111H
	btfsc	DimF		; If DimF = 1 Then Set 'A01111H(D0) = 1
	bsf	A01111H,0
	btfsc	ScoreOnF	; If ScoreOnF = 1 then Set 'A01111H(D1) = 1
	bsf	A01111H,1
	bsf	A01111F		; Set 'A01111F' = 1
	Return
;
Lamp_Test:	; Turn all bulbs on
;
	bsf	LampTestF	; Set LampTestF = 1
	movlw	8	
	movwf	Hours	; Set Hours = 8	Time = 8:88:88
	movwf	Min10s	; Set Min10 = 8
	movwf	Min01s	; Set Min01 = 8
	movwf	Sec10s	; Set Sec10 = 8
	movwf	Sec01s	; Set Sec01 = 8
;
	movwf	Home10	; Set Home10 = 8	Scores = 88
	movwf	Home01	; Set Home01 = 8
	movwf	Guest10	; Set Guest10 = 8
	movwf	Guest01	; Set Guest01 = 8
;
	movlw	3
	movwf	Balls	; Set Balls = 3
	movlw	2
	movwf	Strikes	; Set Strikes = 2
	movwf	Outs	; Set Outs = 2
;
	movlw	8
	movwf	Inn01	; Set Inn01= 8		; Innings = 18 (88)
	movwf	Inn10	; Set Inn10  = 1
;
	bsf	ColonOnF	; Set ColonOnF = 1
	bcf	HornOnF		; Set HornOnF = 0
	bsf	ClockNot0F	; ClockNot0F = 1

	movlw	1
	movwf	HitsCounter
	movwf	ErrorsCounter

	bsf	A01010H,1	; hits on
	bsf	A01100H,1

	bsf	A01101H,1	; errors on
	btfss	SwitchAF
	goto	Lamp_Test05
	bsf	A01001H,1
	goto	Lamp_Test07
Lamp_Test05:
	bsf	A01010H,0
Lamp_Test07:
;
	Call Clock_Module
	Call Score_Module
;
	movlw	250		; Delay 1.5 sec
	call	Delay_Msec
	movlw	250
	call	Delay_Msec
	movlw	250
	call	Delay_Msec
	movlw	250
	call	Delay_Msec
	movlw	250
	call	Delay_Msec
	movlw	250
	call	Delay_Msec
;
	movlw	8
	movwf	Balls	; Set Balls = 8
	movwf	Strikes	; Set Strikes = 8
	movwf	Outs	; Set Outs = 8
;
	Call Misc_Module
;
	Return
;
Send_Byte:	; Send 1 byte (IntWorkL) out serial line (QoutF)
;
	movlw	9		; Set IntCount = 9
	movwf	IntCount
	goto	Send_Byte02	; Send Start Bit
;
;		Send Bit
; ------------	Bit Value	=1	=0
Send_Byte01:
	btfss	STATUS,C	; 2	1
	goto	Send_Byte02	;	2
	bcf	QoutF		; 1
	goto	Send_Byte04	; 2
Send_Byte02:
	bsf	QoutF		;	1
	nop			;	1
Send_Byte04:
	Call	Serial_Delay	; 2	2
	nop			; 1	1
	nop			; 1	1
	rrf	IntWorkL,F	; 1	1   Shift Right IntWorkL
	decfsz	IntCount,F	; 1	2
	goto	Send_Byte01	; 2	2
;		No. of cycles	=13	=14
	nop
	nop
	nop
	bcf	QoutF		; Set QoutF = 1
	Call Serial_Delay	; Stop Bit 1
	Call Serial_Delay	; Stop Bit 2
	Call Serial_Delay	; A little bit extra
	Return
;
Serial_Delay:	; Serial delay timer
;
	; Delay for one Bit time at 2400 Baud (416.7 microsec)
	; Instruction time implies 256 machine cycles
	; 13 cycles are used to setup and call this routine
	; delay must = 256 - 13 = 243 cycles
	; number of cycles per cnt = 3 * (cnt + 1)
	; 3 * (cnt + 1) = 243
	; cnt = (243 / 3) -1= 81-1
	; cnt = 80
;
	movlw	80		; 1
	movwf	IntWork	; 1
Ser_Del01:			; cnt <> 1	cnt = 1
	decfsz	IntWork,F	; 1		2
	goto Ser_Del01	; 2
	return			;		2
				; 2  +	(cnt*3)-1	+	2 	= (cnt * 3) + 3
;
;
;
	END

