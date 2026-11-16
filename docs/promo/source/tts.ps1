Add-Type -AssemblyName System.Speech
$s = New-Object System.Speech.Synthesis.SpeechSynthesizer
$s.SelectVoice('Microsoft Zira Desktop')
$s.Rate = 1
Get-Content 'C:\dev\demo-work\promo\vo.txt' | ForEach-Object {
  $p = $_ -split '\|',2
  $s.SetOutputToWaveFile("C:\dev\demo-work\promo\vo$($p[0]).wav")
  $s.Speak($p[1])
  $s.SetOutputToNull()
}
