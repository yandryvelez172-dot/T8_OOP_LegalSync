Option Explicit

' ============================================================================
' LegalSync v2.0 - Windowless Desktop Launcher for Windows
' Estudio Juridico Torres Jimenez & Asociados | Equipo CodeLex - ESPE
' Launches javaw.exe -Dfile.encoding=UTF-8 -jar LegalSync.jar without console.
' ============================================================================

Dim fso, shell, appDir, jarPath, javawPath, cmd
Set fso = CreateObject("Scripting.FileSystemObject")
Set shell = CreateObject("WScript.Shell")

appDir = fso.GetParentFolderName(WScript.ScriptFullName)
jarPath = fso.BuildPath(appDir, "LegalSync.jar")

If Not fso.FileExists(jarPath) Then
    MsgBox "No se encontr" & ChrW(243) & " el archivo principal LegalSync.jar en:" & vbCrLf & _
           appDir & vbCrLf & vbCrLf & _
           "Reinstale la aplicaci" & ChrW(243) & "n desde setup.exe.", _
           vbCritical, "LegalSync " & ChrW(8212) & " Archivo faltante"
    WScript.Quit 1
End If

javawPath = FindBestJavaw(fso, shell)
If javawPath = "" Then
    MsgBox "No se detect" & ChrW(243) & " Java (JDK 24 o superior) instalado en este equipo." & vbCrLf & vbCrLf & _
           "LegalSync requiere Java SE 24 o superior para ejecutarse." & vbCrLf & _
           "Instale JDK 24+ y vuelva a iniciar LegalSync.", _
           vbCritical, "LegalSync " & ChrW(8212) & " Java JDK 24 Requerido"
    WScript.Quit 1
End If

shell.CurrentDirectory = appDir
cmd = """" & javawPath & """ -Dfile.encoding=UTF-8 -jar """ & jarPath & """"
shell.Run cmd, 0, False
WScript.Quit 0

Function FindBestJavaw(fsoObj, shellObj)
    Dim bestPath, bestMajor, roots, i, rootDir, folder, subFolder, candidate, ver
    bestPath = ""
    bestMajor = -1

    Dim programFiles, localAppData, userProfile, javaHome
    programFiles = shellObj.ExpandEnvironmentStrings("%ProgramFiles%")
    localAppData = shellObj.ExpandEnvironmentStrings("%LOCALAPPDATA%")
    userProfile = shellObj.ExpandEnvironmentStrings("%USERPROFILE%")
    javaHome = shellObj.ExpandEnvironmentStrings("%JAVA_HOME%")

    If javaHome <> "" And javaHome <> "%JAVA_HOME%" Then
        candidate = fsoObj.BuildPath(fsoObj.BuildPath(javaHome, "bin"), "javaw.exe")
        If fsoObj.FileExists(candidate) Then
            ver = ParseMajorVersion(fsoObj.GetFileName(javaHome))
            If ver >= 24 Then
                FindBestJavaw = candidate
                Exit Function
            End If
            bestPath = candidate
            bestMajor = ver
        End If
    End If

    roots = Array( _
        fsoObj.BuildPath(programFiles, "Java"), _
        fsoObj.BuildPath(programFiles, "Eclipse Adoptium"), _
        fsoObj.BuildPath(programFiles, "Microsoft"), _
        fsoObj.BuildPath(programFiles, "BellSoft"), _
        fsoObj.BuildPath(programFiles, "Amazon Corretto"), _
        fsoObj.BuildPath(programFiles, "Zulu"), _
        fsoObj.BuildPath(localAppData, "Programs\Eclipse Adoptium"), _
        fsoObj.BuildPath(userProfile, ".jdks") _
    )

    For i = 0 To UBound(roots)
        rootDir = roots(i)
        If fsoObj.FolderExists(rootDir) Then
            Set folder = fsoObj.GetFolder(rootDir)
            For Each subFolder In folder.SubFolders
                candidate = fsoObj.BuildPath(fsoObj.BuildPath(subFolder.Path, "bin"), "javaw.exe")
                If fsoObj.FileExists(candidate) Then
                    ver = ParseMajorVersion(subFolder.Name)
                    If ver > bestMajor Then
                        bestMajor = ver
                        bestPath = candidate
                    End If
                End If
            Next
        End If
    Next

    If bestMajor >= 24 And bestPath <> "" Then
        FindBestJavaw = bestPath
        Exit Function
    End If

    Dim pathEnv, parts, p, dirEntry
    pathEnv = shellObj.ExpandEnvironmentStrings("%PATH%")
    parts = Split(pathEnv, ";")
    For Each p In parts
        dirEntry = Trim(p)
        If dirEntry <> "" Then
            candidate = fsoObj.BuildPath(dirEntry, "javaw.exe")
            If fsoObj.FileExists(candidate) Then
                If bestPath = "" Then
                    bestPath = candidate
                End If
                Exit For
            End If
        End If
    Next

    FindBestJavaw = bestPath
End Function

Function ParseMajorVersion(folderName)
    Dim idx, ch, numStr, started
    numStr = ""
    started = False
    For idx = 1 To Len(folderName)
        ch = Mid(folderName, idx, 1)
        If ch >= "0" And ch <= "9" Then
            numStr = numStr & ch
            started = True
        ElseIf started Then
            Exit For
        End If
    Next
    If numStr = "" Then
        ParseMajorVersion = 0
    ElseIf CLng(numStr) = 1 And InStr(folderName, "1.8") > 0 Then
        ParseMajorVersion = 8
    Else
        ParseMajorVersion = CLng(numStr)
    End If
End Function
