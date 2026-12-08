package application.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.stream.Stream;

public class FileManager {
	// 쓰기·복사·삭제에 처음 실패한 경로. 예전에는 실패를 조용히 삼켜서, 게임이 파일을 잡고 있어 못 썼을 때도 앱은 성공으로 알았다
	private static volatile String failure;

	/** 작업을 시작하기 전에 불러서 이전 실패 기록을 지운다 */
	public static void clearFailure() {
		failure = null;
	}

	/** 마지막 clearFailure() 뒤로 처음 실패한 경로. 전부 성공했으면 null */
	public static String failure() {
		return failure;
	}

	private static void fail(Object path) {
		if (failure == null) failure = String.valueOf(path);
	}

	// 앱 폴더: 실행 파일(jar, IDE에서는 bin) 바로 위, Data 폴더가 놓인 곳. 알아내지 못하면 null
	private static final Path APP = appDir();

	private static Path appDir() {
		try {
			return Paths.get(FileManager.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent();
		} catch (Exception e) {
			return null;
		}
	}

	/**
	 * 경로 문자열을 Path로 바꾼다. 상대 경로("Data/format/...")는 앱 폴더 기준으로 푼다: 예전에는 앱을 "실행한 위치" 기준이라,
	 * 바로가기의 시작 위치가 다르면 원본을 찾지 못했다. 절대 경로(게임 폴더 쪽)는 그대로다.
	 * 앱 폴더에 그 파일이 없으면 예전처럼 실행 위치 기준으로 돌려주므로, 이전에 되던 경우는 그대로 된다.
	 */
	public static Path path(String s) {
		Path p = Paths.get(s);
		if (APP == null || p.isAbsolute()) return p;
		Path a = APP.resolve(p);
		return Files.exists(a) ? a : p;
	}

	public static String fileToString(String dir) {
		Path p = path(dir);
		String s = new String("");
		try {
			s = Files.readString(p);

		} catch (IOException e) {
		}
		return s;
	}

	public static void copyFile(String sourceDir, String targetDir) {
		Path sourcePath = path(sourceDir);
		Path targetPath = path(targetDir);

		try {
			Files.copy(sourcePath, targetPath, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			fail(targetPath);
		}
	}

	public static void stringToFile(String dir, String content) {
		try {
			Files.writeString(path(dir), content);
		} catch (IOException e) {
			fail(dir);
		}
	}

	public static void deleteDirectory(String dir){
		Path deletePath = path(dir);
		try {
		if (Files.exists(deletePath)) {
			Files.walk(deletePath).sorted(Comparator.reverseOrder()) // 하위부터 삭제
					.forEach(p -> {
						try {
							Files.delete(p);
						} catch (IOException e) {
							fail(p);
						}
					});
		}
		}catch (IOException e) {
			fail(deletePath);
		}
	}

	/**
	 * copyFolder의 반대: sourceDir 아래의 파일마다, targetDir의 같은 자리에 있는 파일을 지운다.
	 * 폴더는 지우지 않는다: 게임의 Scripts나 Default/Flash처럼 유저와 게임의 파일이 섞여 있는 곳이라, 우리가 넣은 파일만 이름으로 골라낸다.
	 */
	public static void deleteCopies(String sourceDir, String targetDir) {
		Path source = path(sourceDir), target = path(targetDir);
		try (Stream<Path> files = Files.walk(source)) {
			files.filter(Files::isRegularFile).forEach(f -> {
				Path copy = target.resolve(source.relativize(f));
				try {
					Files.deleteIfExists(copy); // 이미 없으면 그냥 넘어간다
				} catch (IOException e) {
					fail(copy);
				}
			});
		} catch (IOException e) {
			fail(source);
		}
	}

	/**
	 * sourceDir의 내용물(하위 폴더 포함)을 targetDir에 붓는다. 이미 있는 폴더는 그대로 두고 같은 이름의 파일만 덮어쓴다.
	 * 대상에 없는 폴더는 만든다(targetDir 자신 포함). 파일 하나가 막혀도 나머지는 계속 복사하고, 막힌 대상 경로를 기록한다.
	 */
	public static void copyFolder(String sourceDir, String targetDir) {
		Path source = path(sourceDir), target = path(targetDir);
		try (Stream<Path> tree = Files.walk(source)) { // 폴더가 그 안의 파일보다 먼저 나온다
			tree.forEach(from -> {
				Path to = target.resolve(source.relativize(from));
				try {
					if (Files.isDirectory(from)) Files.createDirectories(to);
					else Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException e) {
					fail(to); // 막힌 곳은 대상(게임 폴더) 쪽이다
				}
			});
		} catch (IOException e) {
			fail(source); // 원본 폴더를 읽지 못했다
		}
	}
}
